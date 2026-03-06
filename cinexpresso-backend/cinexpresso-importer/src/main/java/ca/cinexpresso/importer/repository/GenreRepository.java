package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.models.Genre;
import ca.cinexpresso.importer.tmdb.dto.TmdbGenreDto;

import java.sql.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// GenreRepository : Repository JDBC pour la table Genres.

// Repository JDBC (Persistence Layer) : est responsable des opérations JDBC liées à une table spécifique.
//
//	Rôle :
//	 - Encapsule les requêtes SQL et le mapping base de données <-> objets Java.
//	 - Centralise l’accès à une table afin d’éviter la duplication de SQL.
//
//	Conventions :
//	 - Stateless : ne conserve aucun état ni Connection.
//	 - Compatible usage transactionnel (Connection fournie) ou autonome (ouvre/ferme sa propre Connection).
//	 - Ne contient aucune logique métier ni logique réseau.

// Spécifique à Genres :
//	- Upsert idempotent des genres TMDb (name/slug/source).
//	- Création des liens film <-> genres via Movie_Genres (INSERT IGNORE) en batch.

public class GenreRepository {

    // Cache mémoire (process-local) : tmdb_id -> genre_id interne
	// Réduit les round-trips DB lors des imports batch où les mêmes genres reviennent souvent.
    private final Map<Integer, Integer> tmdbIdToGenreId = new HashMap<>();

    public GenreRepository() {
    }

	// ------------------------------------------------------------
    // Find ID by Tmdb ID : Lookup simple d’un genre par tmdb_id (sans cache).
    //
    // - Méthode transaction-friendly : utilise la Connection fournie (ne la ferme pas).
    // - Retourne null si absent.
	// ------------------------------------------------------------
    public Integer findIdByTmdbId(Connection conn, int tmdbId) throws SQLException {
        String sql = "SELECT genre_id FROM Genres WHERE tmdb_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, tmdbId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("genre_id");
                }
            }
        }

        return null;
    }
    
    public Integer findIdByTmdbId(int tmdbId) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return findIdByTmdbId(conn, tmdbId);
        }
    }

	// ------------------------------------------------------------
    // Find ID by Tmdb ID : Lookup avec cache mémoire.
    //
    // - Retourne immédiatement si tmdb_id est déjà en cache.
    // - Sinon fait un SELECT DB et met en cache si trouvé.
    // - Méthode transaction-friendly : utilise la Connection fournie.
	// ------------------------------------------------------------
    public Integer findIdByTmdbIdCached(Connection conn, int tmdbId) throws SQLException {
        Integer cached = tmdbIdToGenreId.get(tmdbId);
        if (cached != null) {
            return cached;
        }

        Integer fromDb = findIdByTmdbId(conn, tmdbId);
        if (fromDb != null) {
            tmdbIdToGenreId.put(tmdbId, fromDb);
        }

        return fromDb;
    }

    public Integer findIdByTmdbIdCached(int tmdbId) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return findIdByTmdbIdCached(conn, tmdbId);
        }
    }
    
	// ------------------------------------------------------------
    // Upsert From Tmdb : Upsert idempotent d’un genre provenant de TMDb.
    //
    // Détails :
    //  - Insère si absent, sinon met à jour name/slug/source.
    //  - Génère un slug déterministe à partir du name (slugify).
    //  - Met à jour le cache tmdb_id -> genre_id.
    //
    // Retour : genre_id interne correspondant au tmdb_id.
    //
    // Note : en cas d’UPDATE, certains drivers ne retournent pas de generatedKeys, 
    //		  donc fallback : re-lookup via SELECT.
	// ------------------------------------------------------------
    public int upsertFromTmdb(Connection conn, int tmdbId, String name) throws SQLException {
        String slug = slugify(name);

        String sql = """
            INSERT INTO Genres (tmdb_id, name, slug, isNiche, source)
            VALUES (?, ?, ?, 0, 'tmdb')
            ON DUPLICATE KEY UPDATE
                name  = VALUES(name),
                slug  = VALUES(slug),
                source = VALUES(source)
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, tmdbId);
            ps.setString(2, name);
            ps.setString(3, slug);

            ps.executeUpdate();

            // Cas 1: nouvelle ligne insérée -> getGeneratedKeys
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int genreId = keys.getInt(1);
                    tmdbIdToGenreId.put(tmdbId, genreId);
                    Log.info("Genre inserted (TMDB): genre_id=%d, tmdb_id=%d, name=%s",
                             genreId, tmdbId, name);
                    return genreId;
                }
            }

            // Cas 2: ligne existante mise à jour -> on refait un SELECT
            Integer existingId = findIdByTmdbId(conn, tmdbId);
            if (existingId != null) {
                tmdbIdToGenreId.put(tmdbId, existingId);
                Log.debug("Genre updated (TMDB): genre_id=%d, tmdb_id=%d, name=%s",
                          existingId, tmdbId, name);
                return existingId;
            }

            throw new SQLException("upsertFromTmdb failed: no genre_id found for tmdb_id=" + tmdbId);
        }
    }
    
    public int upsertFromTmdb(int tmdbId, String name) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return upsertFromTmdb(conn, tmdbId, name);
        }
    }

	// ------------------------------------------------------------
    // Get or Create From Tmdb : Helper “get-or-create” pour le pipeline d’import.
    //
    // - Vérifie le cache,
    // - sinon vérifie la DB,
    // - sinon crée via upsertFromTmdb.
    // - Retourne toujours un genre_id interne.
	// ------------------------------------------------------------
    public int getOrCreateFromTmdb(Connection conn, int tmdbId, String name) throws SQLException {
        Integer cached = tmdbIdToGenreId.get(tmdbId);
        if (cached != null) {
            return cached;
        }

        Integer existing = findIdByTmdbId(conn, tmdbId);
        if (existing != null) {
            tmdbIdToGenreId.put(tmdbId, existing);
            return existing;
        }

        return upsertFromTmdb(conn, tmdbId, name);
    }
    
    public int getOrCreateFromTmdb(int tmdbId, String name) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return getOrCreateFromTmdb(conn, tmdbId, name);
        }
    }

    // ------------------------------------------------------------
    // Upsert Links for Movie : Upsert des genres TMDb d’un film et création des liens Movie_Genres.
    //
    // Comportement :
    //  - Ignore liste null/vide.
    //  - Assure l’existence du genre (getOrCreateFromTmdb).
    //  - Crée le lien (movie_id, genre_id) via INSERT IGNORE (évite doublons).
    //  - Exécute le linking en batch pour performance.
    // Notes :
    //  - Méthode transaction-friendly : utilise la Connection fournie.
    //  - Attendu par ImportBatchTopMovies.
    // ------------------------------------------------------------
    public void upsertLinksForMovie(Connection conn, int movieId, List<TmdbGenreDto> genres) throws SQLException {
        if (genres == null || genres.isEmpty()) return;

        String linkSql = "INSERT IGNORE INTO Movie_Genres (movie_id, genre_id) VALUES (?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(linkSql)) {
            for (TmdbGenreDto g : genres) {
                if (g == null) continue;
                int tmdbId = g.getId();
                String name = g.getName();
                int genreId = getOrCreateFromTmdb(conn, tmdbId, name);

                ps.setInt(1, movieId);
                ps.setInt(2, genreId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    // ---------------------------------------------------------------------
    // Clear Cache : Vide le cache mémoire tmdb_id -> genre_id.
    // 				 Utile entre deux gros imports ou pour tests afin d’éviter les effets de bord.
    // ---------------------------------------------------------------------
    public void clearCache() {
        tmdbIdToGenreId.clear();
    }
    
    // ---------------------------------------------------------------------
    // Slugify : Construit un slug simple et stable à partir d’un nom de genre.
    //
    // - minuscule, trim
    // - espaces/underscores -> '-'
    // - supprime les caractères non [a-z0-9-]
    // - fallback anti-slug-vide : "genre-<timestamp>"
    // ---------------------------------------------------------------------
    private String slugify(String input) {
        if (input == null) {
            return null;
        }

        String s = input.trim().toLowerCase();

        // Remplace les espaces et underscores par des tirets
        s = s.replaceAll("[\\s_]+", "-");

        // Supprime les caractères non alphanumériques / tirets
        s = s.replaceAll("[^a-z0-9-]", "");

        // Évite les slugs vides
        if (s.isEmpty()) {
            s = "genre-" + System.currentTimeMillis();
        }

        return s;
    }
}
