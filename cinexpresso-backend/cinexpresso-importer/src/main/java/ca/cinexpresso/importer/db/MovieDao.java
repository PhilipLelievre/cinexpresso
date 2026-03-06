package ca.cinexpresso.importer.db;


import ca.cinexpresso.importer.models.Movie;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

// MovieDao : DAO (Data Access Object) JDBC simple pour la table Movies.
//
// Rôle :
//	- Fournit des opérations JDBC de base (insert, exists).
//	- Encapsule le SQL minimal nécessaire à la persistance d’un Movie.
//
// Conventions :
//	- Stateless : ne conserve aucun état ni Connection.
//	- Chaque méthode ouvre/ferme sa propre Connection.
//	- Ne gère pas les transactions complexes ni les relations.
//
// Note :
//	- Cette classe représente une version simple du pattern DAO, contrairement aux Repository plus riches utilisés 
//	  dans l’import TMDb.

public class MovieDao {

    // Requête d’insertion simple d’un film (sans upsert).
    // N’insère que les champs principaux techniques (pas les relations).
    private static final String INSERT_SQL = """
        INSERT INTO Movies (
            tmdb_id,
            release_date,
            runtime,
            budget,
            revenue,
            poster_path,
            backdrop_path,
            trailer_youtube_k
        ) VALUES (
            ?, ?, ?, ?, ?, ?, ?, ?
        )
        """;

    // Requête d’existence rapide basée sur tmdb_id. Utilise SELECT 1 + LIMIT 1 pour optimisation.
    private static final String EXISTS_BY_TMDB_ID_SQL = """
        SELECT 1 FROM Movies WHERE tmdb_id = ? LIMIT 1
        """;

    // ------------------------------------------------------------
    // Insert : Insère un film dans la table Movies.
    //
    // Comportement :
    //  - Mappe explicitement chaque champ Java vers son type SQL.
    //  - Gère les valeurs nullables proprement via setNull(...).
    //  - Ne fait pas d’upsert : suppose que la ligne n’existe pas déjà.
    //
    // Details :
    //  - Ouvre/ferme automatiquement une Connection.
    //  - Ne retourne pas l’identifiant généré.
	// ------------------------------------------------------------
    public void insert(Movie movie) throws SQLException {
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(INSERT_SQL)) {

            // tmdb_id (INT UNSIGNED NULL)
            if (movie.getTmdbId() != null) {
                ps.setInt(1, movie.getTmdbId());
            } else {
                ps.setNull(1, java.sql.Types.INTEGER);
            }

            // release_date (DATE NULL) – on part d'un String "YYYY-MM-DD"
            if (movie.getReleaseDate() != null && !movie.getReleaseDate().isBlank()) {
                ps.setDate(2, Date.valueOf(movie.getReleaseDate())); // java.sql.Date
            } else {
                ps.setNull(2, java.sql.Types.DATE);
            }

            // runtime (SMALLINT UNSIGNED NULL)
            if (movie.getRuntime() != null) {
                ps.setInt(3, movie.getRuntime());
            } else {
                ps.setNull(3, java.sql.Types.SMALLINT);
            }

            // budget (BIGINT UNSIGNED NULL)
            if (movie.getBudget() != null) {
                ps.setLong(4, movie.getBudget());
            } else {
                ps.setNull(4, java.sql.Types.BIGINT);
            }

            // revenue (BIGINT UNSIGNED NULL)
            if (movie.getRevenue() != null) {
                ps.setLong(5, movie.getRevenue());
            } else {
                ps.setNull(5, java.sql.Types.BIGINT);
            }

            // poster_path (VARCHAR(400) NULL)
            if (movie.getPosterPath() != null) {
                ps.setString(6, movie.getPosterPath());
            } else {
                ps.setNull(6, java.sql.Types.VARCHAR);
            }

            // backdrop_path (VARCHAR(400) NULL)
            if (movie.getBackdropPath() != null) {
                ps.setString(7, movie.getBackdropPath());
            } else {
                ps.setNull(7, java.sql.Types.VARCHAR);
            }

            // trailer_youtube_k (VARCHAR(20) NULL)
            if (movie.getTrailerYoutubeKey() != null) {
                ps.setString(8, movie.getTrailerYoutubeKey());
            } else {
                ps.setNull(8, java.sql.Types.VARCHAR);
            }

            ps.executeUpdate();
        }
    }

	// ------------------------------------------------------------
    // Exists By Tmdb ID : Vérifie l’existence d’un film par tmdb_id.
	// ------------------------------------------------------------
    public boolean existsByTmdbId(int tmdbId) throws SQLException {
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(EXISTS_BY_TMDB_ID_SQL)) {

            ps.setInt(1, tmdbId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }
}

