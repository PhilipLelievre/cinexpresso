package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.models.MovieCard;
import ca.cinexpresso.importer.tmdb.TmdbMovieDto;

import java.sql.*;

// MovieCardRepository : Repository JDBC pour la table MovieCard_Translations.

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

//	Spécifique à MovieCard_Translations :
//	 - Gère les traductions localisées (title, overview, tagline).
//	 - Implémente un upsert idempotent par (movie_id, locale_lang_id).
//	 - Conçu pour supporter l’import multilingue depuis TMDb.

public class MovieCardRepository {

    public MovieCardRepository() {
    }

	// ------------------------------------------------------------
    // Upsert : Upsert idempotent d’une traduction de film.
    // 
    // Détails :
    //  - Insére si absent.
    //  - Met à jour si déjà présent (clé unique movie_id + locale_lang_id).
    //  - Méthode transaction-friendly : utilise la Connection fournie.
    //
    // Note :
    //	- is_original : indique si cette traduction correspond à la langue originale du film.
    //					Actuellement fixé à false (logique ajustable selon movie.getOriginalLanguage()).
	// ------------------------------------------------------------
    public void upsert(Connection conn, MovieCard card) throws SQLException {
        String sql = """
            INSERT INTO MovieCard_Translations (
                movie_id,
                locale_lang_id,
                title,
                overview,
                tagline,
                is_original
            )
            VALUES (?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                title       = VALUES(title),
                overview    = VALUES(overview),
                tagline     = VALUES(tagline),
                is_original = VALUES(is_original)
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, card.getMovieId());
            ps.setString(2, card.getLocaleLangId());
            ps.setString(3, card.getTitle());
            ps.setString(4, card.getOverview());
            ps.setString(5, card.getTagline());
            ps.setBoolean(6, card.isOriginal());

            ps.executeUpdate();
            Log.debug("MovieCard upserted: movie_id=%d, locale=%s",
                      card.getMovieId(), card.getLocaleLangId());
        }
    }
    public void upsert(MovieCard card) throws SQLException {
        try (Connection c = Database.getConnection()) {
            upsert(c, card);
        }
    }

	// ------------------------------------------------------------
    // Upsert Card Translation : Construit et persiste une traduction MovieCard à partir d’un DTO TMDb.
    // 
    // Détails :
    //  - Transforme les champs title / overview / tagline selon la locale fournie.
    //  - Délègue à upsert(...) pour la persistance.
	// ------------------------------------------------------------
    public void upsertCardTranslation(Connection conn, int movieId, String locale, TmdbMovieDto movie) throws SQLException {
        if (movie == null) return;

        MovieCard card = new MovieCard();
        card.setMovieId(movieId);
        card.setLocaleLangId(locale);
        card.setTitle(movie.getTitle());
        card.setOverview(movie.getOverview());
        card.setTagline(movie.getTagline());
        card.setOriginal(false); // True s'il on veut locale == movie.getOriginalLanguage() etc.

        upsert(conn, card);
    }
}
