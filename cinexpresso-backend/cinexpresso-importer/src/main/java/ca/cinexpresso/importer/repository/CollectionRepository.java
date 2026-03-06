package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.tmdb.dto.TmdbCollectionDto;
import ca.cinexpresso.importer.core.Log;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;

// CollectionRepository : Repository JDBC pour la table Collections.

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

//	Spécifique à Collections :
//	 - Upsert idempotent par tmdb_id et retour systématique du collection_id interne (LAST_INSERT_ID(collection_id)) 
//	   pour simplifier le pipeline d’import.
//	 - Permet de rattacher/détacher facilement Movies.collection_id depuis le payload TMDb.

public class CollectionRepository {

    public CollectionRepository() {
    }

	// ------------------------------------------------------------
    // Find ID by TMDB ID : Retourne l’identifiant interne (collection_id) associé à un tmdb_id.
    //
    // - Méthode transaction-friendly : utilise la Connection fournie (ne la ferme pas).
    // - Retourne null si absent.
	// ------------------------------------------------------------
    public Integer findIdByTmdbId(Connection conn, int tmdbId) throws SQLException {
        String sql = "SELECT collection_id FROM Collections WHERE tmdb_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, tmdbId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("collection_id");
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
    // Upsert : Upsert idempotent d’une collection depuis TMDb.
    //
    // - Ignore les collections sans nom (blank) et retourne 0 (pas persisté).
    // - INSERT ... ON DUPLICATE KEY UPDATE pour tolérer les ré-exécutions.
    // - LAST_INSERT_ID(collection_id) permet de récupérer l’id interne même en cas d’UPDATE.
    // - Retourne collection_id interne (ou 0 si skip).
	// ------------------------------------------------------------
    public int upsert(Connection conn, TmdbCollectionDto c) throws SQLException {
    	String name = c.getName();
    	if (name == null || name.isBlank()) {
    	    Log.warn("Skip collection tmdb_id=%d (blank name)", c.getId());
    	    return 0;
    	}

        String sql = """
        		INSERT INTO Collections (tmdb_id, name, overview, poster_path, backdrop_path)
        		VALUES (?, ?, ?, ?, ?)
        		ON DUPLICATE KEY UPDATE
        		 name = VALUES(name),
        		 overview = VALUES(overview),
        		 poster_path = VALUES(poster_path),
        		 backdrop_path = VALUES(backdrop_path),
        		 collection_id = LAST_INSERT_ID(collection_id)
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, c.getId());
            ps.setString(2, c.getName());           // name est NULL-able dans ton schema => OK

            if (c.getOverview() != null && !c.getOverview().isBlank()) {
                ps.setString(3, c.getOverview());
            } else {
                ps.setNull(3, Types.LONGVARCHAR);
            }

            ps.setString(4, c.getPosterPath());
            ps.setString(5, c.getBackdropPath());

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        }

        // fallback si UPDATE (pas de generated key)
        Integer existing = findIdByTmdbId(conn, c.getId());
        if (existing != null) return existing;

        throw new SQLException("Failed to upsert Collection tmdb_id=" + c.getId());
    }

    public int upsert(TmdbCollectionDto c) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return upsert(conn, c);
        }
    }

	// ------------------------------------------------------------
    // Upsert From Movie : Upsert la collection “belongs_to_collection” d’un film à partir du payload de movie 
    //					   et synchronise le FK Movies.collection_id.
    //
    // Cas :
    //  - belongsToCollection == null : le film n’appartient à aucune collection -> FK mis à NULL.
    //  - sinon : upsert de la collection puis UPDATE du film avec collection_id.
    //
    // Détails :
    //  - Retourne l’identifiant interne de la collection (ou null si aucune collection).
    //  - Méthode transaction-friendly : utilise la Connection fournie.
	// ------------------------------------------------------------
    public Integer upsertFromMovie(Connection conn, int movieId, TmdbCollectionDto belongsToCollection) throws SQLException {
        if (belongsToCollection == null) {
            // movie n'appartient à aucune collection
            String clear = "UPDATE Movies SET collection_id = NULL WHERE movie_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(clear)) {
                ps.setInt(1, movieId);
                ps.executeUpdate();
            }
            return null;
        }

        int collectionId = upsert(conn, belongsToCollection);

        String sql = "UPDATE Movies SET collection_id = ? WHERE movie_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, collectionId);
            ps.setInt(2, movieId);
            ps.executeUpdate();
        }

        return collectionId;
    }
    
    public Integer upsertFromMovie(int movieId, TmdbCollectionDto belongsToCollection) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return upsertFromMovie(conn, movieId, belongsToCollection);
        }
    }
}
