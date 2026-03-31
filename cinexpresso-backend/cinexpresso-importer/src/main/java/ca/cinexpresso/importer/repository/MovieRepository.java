package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.models.Movie;
import ca.cinexpresso.importer.models.MovieRef;
import ca.cinexpresso.importer.tmdb.TmdbMovieDto;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

// MovieRepository : Repository JDBC pour la table Movies.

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

// Spécifique à la table Movies :
//	- Gère le lookup par tmdb_id et la résolution de l’identifiant interne.
//	- Implémente des opérations idempotentes (INSERT ... ON DUPLICATE KEY UPDATE) adaptées aux imports batch.
//	- Supporte la création de stubs minimaux (tmdb_id seulement) pour permettre un pipeline d’import en plusieurs 
//	  phases.
//	- Gère la mise à jour progressive des détails (TMDb DTO -> Movies).

public class MovieRepository {


    public MovieRepository() {
    }

	// ------------------------------------------------------------
    // Find Internal ID By Tmdb ID : Retourne l'identifiant interne (movie_id) associé à un tmdb_id, 
    //								 ou null si absent.
    //
    // Méthode "transaction-friendly" : utilise la Connection fournie (ne la ferme pas).
	// ------------------------------------------------------------
    public Integer findInternalIdByTmdbId(Connection conn, int tmdbId) throws SQLException {
        String sql = "SELECT movie_id FROM Movies WHERE tmdb_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, tmdbId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("movie_id");
            }
        }
        return null;
    }

    // Surcharge convenience : ouvre/ferme une Connection automatiquement.
    // Utile hors transaction explicite.
    public Integer findInternalIdByTmdbId(int tmdbId) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return findInternalIdByTmdbId(conn, tmdbId);
        }
    }

	// ------------------------------------------------------------
    // Insert : Insère (ou met à jour) un film.
    // 
    // Détails :
    //  - INSERT ... ON DUPLICATE KEY UPDATE pour rendre l'opération idempotente (ré-import safe).
    //  - RETURN_GENERATED_KEYS : retourne l'id en cas d'insert.
    //  -  En cas d'update (donc pas de clé générée), fallback : re-lookup via tmdb_id.
    // 
    // Retour : movie_id interne de la ligne persistée.
    // 
    // Important : La contrainte UNIQUE sur tmdb_id doit exister côté DB pour que l'upsert soit fiable.
	// ------------------------------------------------------------
    public int insert(Connection conn, Movie movie) throws SQLException {
        String sql = """
            INSERT INTO Movies (
                tmdb_id,
                release_date,
                runtime,
                budget,
                revenue,
                poster_path,
                backdrop_path,
                trailer_youtube_k,
                homepage,
                vote_average,
                vote_count,
                popularity,
                collection_id,
                imdb_id
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                release_date = VALUES(release_date),
                runtime = VALUES(runtime),
                budget = VALUES(budget),
                revenue = VALUES(revenue),
                poster_path = VALUES(poster_path),
                backdrop_path = VALUES(backdrop_path),
                trailer_youtube_k = VALUES(trailer_youtube_k),
                homepage = VALUES(homepage),
                vote_average = VALUES(vote_average),
                vote_count = VALUES(vote_count),
                popularity = VALUES(popularity),
                collection_id = VALUES(collection_id),
                imdb_id = VALUES(imdb_id)
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            if (movie.getTmdbId() != null) ps.setInt(1, movie.getTmdbId());
            else ps.setNull(1, Types.INTEGER);

            String rawDate = movie.getReleaseDate();
            if (rawDate != null && !rawDate.isBlank()) ps.setDate(2, Date.valueOf(rawDate));
            else ps.setNull(2, Types.DATE);

            if (movie.getRuntime() != null) ps.setInt(3, movie.getRuntime());
            else ps.setNull(3, Types.SMALLINT);

            if (movie.getBudget() != null) ps.setLong(4, movie.getBudget());
            else ps.setNull(4, Types.BIGINT);

            if (movie.getRevenue() != null) ps.setLong(5, movie.getRevenue());
            else ps.setNull(5, Types.BIGINT);

            ps.setString(6, movie.getPosterPath());
            ps.setString(7, movie.getBackdropPath());
            ps.setString(8, movie.getTrailerYoutubeKey());
            ps.setString(9, movie.getHomepage());

            if (movie.getVoteAverage() != null) ps.setBigDecimal(10, BigDecimal.valueOf(movie.getVoteAverage()));
            else ps.setNull(10, Types.DECIMAL);

            if (movie.getVoteCount() != null) ps.setInt(11, movie.getVoteCount());
            else ps.setNull(11, Types.INTEGER);

            if (movie.getPopularity() != null) ps.setBigDecimal(12, BigDecimal.valueOf(movie.getPopularity()));
            else ps.setNull(12, Types.DECIMAL);

            if (movie.getCollectionId() != null) ps.setInt(13, movie.getCollectionId());
            else ps.setNull(13, Types.INTEGER);

            ps.setString(14, movie.getImdbId());

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    Log.info("Movie inserted: movie_id=%d, tmdb_id=%d", id, movie.getTmdbId());
                    return id;
                }
            }

            // fallback si UPDATE
            if (movie.getTmdbId() != null) {
                Integer existing = findInternalIdByTmdbId(conn, movie.getTmdbId());
                if (existing != null) return existing;
            }
        }

        throw new SQLException("Failed to insert Movie");
    }

    public int insert(Movie movie) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return insert(conn, movie);
        }
    }

	// ------------------------------------------------------------
    // Find All With Tmdb ID : Retourne toutes les références (movie_id, tmdb_id) pour les films TMDB.
    // 						   Typiquement utilisé pour itérer sur un dataset existant (ex: enrichissement, backfill).
	// ------------------------------------------------------------
    public List<MovieRef> findAllWithTmdbId() throws SQLException {
        String sql = "SELECT movie_id, tmdb_id FROM Movies WHERE tmdb_id IS NOT NULL";

        List<MovieRef> movies = new ArrayList<>();

        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                int movieId = rs.getInt("movie_id");
                int tmdbId  = rs.getInt("tmdb_id");
                movies.add(new MovieRef(movieId, tmdbId));
            }
        }
        return movies;
    }
    
	// ------------------------------------------------------------
    // Upsert Stub If Missing : Garantit l'existence d'une ligne Movies pour un tmdb_id donné.
    // 
    // Usage : Permet de créer un "stub" minimal (tmdb_id seulement) afin de satisfaire des FK avant d'avoir 
    // 		   tous les détails (pipeline d'import en plusieurs phases).
    // 
    // Détails :
    //  - Si déjà présent : retourne le movie_id existant.
    //  - Sinon : INSERT avec ON DUPLICATE KEY UPDATE no-op, puis retourne la clé générée.
    //  - Fallback rare : re-lookup en cas d'absence de generatedKeys.
    //  
    //  Retour : movie_id interne associé au tmdb_id.
	// ------------------------------------------------------------
    public int upsertStubIfMissing(Connection conn, int tmdbId) throws SQLException {
        Integer existing = findInternalIdByTmdbId(conn, tmdbId);
        if (existing != null) return existing;

        String sql = """
        		INSERT INTO Movies (tmdb_id)
        		VALUES (?)
        		ON DUPLICATE KEY UPDATE
        		movie_id = movie_id
                """;

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, tmdbId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        }

        // ultra fallback (rare)
        Integer after = findInternalIdByTmdbId(conn, tmdbId);
        if (after != null) return after;

        throw new SQLException("Failed to upsert stub movie tmdb_id=" + tmdbId);
    }

    public int upsertStubIfMissing(int tmdbId) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return upsertStubIfMissing(conn, tmdbId);
        }
    }
    
    // ------------------------------------------------------------
    // Update from TMDb DTO (details) : Met à jour les champs détails d'un film à partir d'un DTO TMDb.
    //
    // Notes :
    //	- collectionId est l'identifiant INTERNE (table Collections), pas le tmdb collection_id.
    //	- Cette méthode suppose que la ligne Movies existe déjà (movie_id connu).
    // ------------------------------------------------------------
    public void updateFromTmdb(Connection conn, int movieId, TmdbMovieDto dto, Integer collectionId) throws SQLException {
        String sql = """
            UPDATE Movies
            SET
                release_date       = ?,
                runtime            = ?,
                budget             = ?,
                revenue            = ?,
                poster_path        = ?,
                backdrop_path      = ?,
                homepage           = ?,
                vote_average       = ?,
                vote_count         = ?,
                popularity         = ?,
                collection_id      = ?,
                imdb_id            = ?
            WHERE movie_id = ?
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            // release_date
            String rawDate = dto.getReleaseDate(); // adapte si ton DTO c'est dto.releaseDate()
            if (rawDate != null && !rawDate.isBlank()) ps.setDate(1, Date.valueOf(rawDate));
            else ps.setNull(1, Types.DATE);

            // runtime
            Integer runtime = dto.getRuntime();
            if (runtime != null) ps.setInt(2, runtime);
            else ps.setNull(2, Types.SMALLINT);

            // budget / revenue
            Long budget = dto.getBudget();
            if (budget != null) ps.setLong(3, budget);
            else ps.setNull(3, Types.BIGINT);

            Long revenue = dto.getRevenue();
            if (revenue != null) ps.setLong(4, revenue);
            else ps.setNull(4, Types.BIGINT);

            // paths  homepage
            ps.setString(5, dto.getPosterPath());
            ps.setString(6, dto.getBackdropPath());
            ps.setString(7, dto.getHomepage());

            // vote_average / vote_count / popularity
            Double voteAvg = dto.getVoteAverage();
            if (voteAvg != null) ps.setBigDecimal(8, BigDecimal.valueOf(voteAvg));
            else ps.setNull(8, Types.DECIMAL);

            Integer voteCount = dto.getVoteCount();
            if (voteCount != null) ps.setInt(9, voteCount);
            else ps.setNull(9, Types.INTEGER);

            Double pop = dto.getPopularity();
            if (pop != null) ps.setBigDecimal(10, BigDecimal.valueOf(pop));
            else ps.setNull(10, Types.DECIMAL);

            // collection_id (INTERNAL id from Collections table)
            if (collectionId != null) ps.setInt(11, collectionId);
            else ps.setNull(11, Types.INTEGER);

            // imdb_id          
            ps.setString(12, emptyToNull(dto.getImdbId()));

            // WHERE
            ps.setInt(13, movieId);

            ps.executeUpdate();
        }
    }
    
    // ------------------------------------------------------------
    // Update Trailer key (youtube) : Met à jour la clé YouTube du trailer (trailer_youtube_k) à partir des vidéos TMDb.
    //
    // Note : sélection simple pour l'instant qui priorise un "Trailer" YouTube, sinon fallback sur "Teaser".
    // ------------------------------------------------------------
    public void updateTrailerKey(Connection conn, int movieId, TmdbMovieDto dto) throws SQLException {
        String key = pickYoutubeTrailerKey(dto);

        String sql = """
            UPDATE Movies
            SET trailer_youtube_k = ?
            WHERE movie_id = ?
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, key); // peut être null -> OK, ça met NULL
            ps.setInt(2, movieId);
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------
    // Pick Youtube Trailer Key : Sélectionne une clé YouTube "best effort" depuis la liste des vidéos TMDb.
    //
    // Détails :
    //	- Prend le premier Trailer YouTube trouvé (prioritaire),
    //	- Sinon conserve un Teaser YouTube comme fallback, Sinon : null.
    //	
    // Note : choix volontairement simple et déterministe (suffisant pour l'import batch).
    // ------------------------------------------------------------
    private String pickYoutubeTrailerKey(TmdbMovieDto dto) {
        // dto.getVideos().getResults() -> List<TmdbVideo>
        var videos = dto.getVideos();
        if (videos == null || videos.getResults() == null) return null;

        String bestTrailer = null;
        String bestTeaser  = null;

        for (var v : videos.getResults()) {
            if (v == null) continue;
            String site = v.getSite();
            String type = v.getType();
            String key  = v.getKey();

            if (key == null || key.isBlank()) continue;
            if (site == null || !site.equalsIgnoreCase("YouTube")) continue;

            // Trailer prioritaire
            if (type != null && type.equalsIgnoreCase("Trailer")) {
                bestTrailer = key;
                break; // 1er trailer youtube => on prend (simple & efficace)
            }

            // fallback teaser si pas de trailer
            if (bestTeaser == null && type != null && type.equalsIgnoreCase("Teaser")) {
                bestTeaser = key;
            }
        }

        return bestTrailer != null ? bestTrailer : bestTeaser;
    }
    
    private static String emptyToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }

}
