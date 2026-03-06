package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.models.Language;
import ca.cinexpresso.importer.tmdb.dto.TmdbSpokenLanguageDto;

import java.sql.*;
import java.util.List;

// LanguageRepository : Repository JDBC pour la table Languages.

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

// Spécifique à Languages :
//	- Upsert idempotent des langues par code ISO-639-1.
//	- Création des liens film <-> langues audio (INSERT IGNORE).
//	- Supporte une règle simple de langue principale (is_primary).

public class LanguageRepository {

    public LanguageRepository() {
    }
    
	// ------------------------------------------------------------
    // Upsert : Upsert idempotent d’une langue par code ISO-639-1.
    //
    // - Normalise le nom (trim, fallback vers le code si vide).
    // - INSERT ... ON DUPLICATE KEY UPDATE pour tolérer les ré-imports.
    // - Méthode transaction-friendly : utilise la Connection fournie.
	// ------------------------------------------------------------
    public void upsert(Connection conn, String iso639_1, String name) throws SQLException {
    	
    	String safeName = (name == null) ? "" : name.trim();
    	if (safeName.isEmpty()) {
    	    safeName = iso639_1;        // fallback (ou "Unknown")
    	}

        String sql = """
            INSERT INTO Languages (iso639_1, name)
            VALUES (?, ?)
            ON DUPLICATE KEY UPDATE
                name = VALUES(name)
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, iso639_1);
            ps.setString(2, safeName);
            ps.executeUpdate();
        }
    }

	// ------------------------------------------------------------
    // Link Movie Language : Crée le lien entre un film et une langue audio dans Movie_Audio_Languages.
    //
    // - Utilise INSERT IGNORE pour éviter les doublons.
    // - isPrimary indique si la langue est marquée comme principale pour le film.
    // - Méthode transaction-friendly : utilise la Connection fournie.
	// ------------------------------------------------------------
    public void linkMovieLanguage(Connection conn, long movieId, String iso639_1, boolean isPrimary) throws SQLException {
        String sql = """
            INSERT IGNORE INTO Movie_Audio_Languages (movie_id, language_id, is_primary)
            VALUES (?, ?, ?)
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, movieId);
            ps.setString(2, iso639_1);
            ps.setBoolean(3, isPrimary);
            ps.executeUpdate();
        }
    }
    
	// ------------------------------------------------------------
    // Upsert Languages and Links : Upsert en chaîne des langues parlées d’un film (TMDb) et création des liens.
    //
    // Comportement :
    //  - Ignore liste null/vide.
    //  - Skip les entrées invalides (null ou code ISO vide).
    //  - Upsert chaque langue avant de créer le lien.
    //  - Marque la première langue comme is_primary (règle simple).
    //
    // Méthode transaction-friendly : utilise la Connection fournie.
	// ------------------------------------------------------------
    public void upsertLanguagesAndLinks(
            Connection conn,
            long movieId,
            List<TmdbSpokenLanguageDto> langs
    ) throws SQLException {
        if (langs == null || langs.isEmpty()) return;

        boolean first = true;
        for (TmdbSpokenLanguageDto l : langs) {
            if (l == null) continue;
            String code = l.getIso6391();
            if (code == null || code.isBlank()) continue;

            // TMDb: english_name       **********************************************************
            String name = l.getEnglishName();

            upsert(conn, code, name);
            linkMovieLanguage(conn, movieId, code, first); // premier = primary (simple règle)
            first = false;
        }
    }

    public void upsert(Language lang) throws SQLException {
        String sql = """
            INSERT INTO Languages (iso639_1, name)
            VALUES (?, ?)
            ON DUPLICATE KEY UPDATE
                name = VALUES(name)
            """;

        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, lang.getIso639_1());
            ps.setString(2, lang.getName());

            ps.executeUpdate();
            Log.debug("Language upserted: %s", lang.getIso639_1());
        }
    }
}
