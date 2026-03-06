package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.models.Country;
import ca.cinexpresso.importer.tmdb.dto.TmdbProductionCountryDto;

import java.sql.*;
import java.util.List;

// CountryRepository : Repository JDBC pour la table Countries.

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

// Spécifique à Countries :
//	- Upsert idempotent des pays par code ISO-2.
//	- Création des liens film <-> pays (Movie_Countries) avec INSERT IGNORE.

public class CountryRepository {

    public CountryRepository() {
    }
    
	// ------------------------------------------------------------
    // Upsert V1 : Upsert idempotent d’un pays (Countries) par code ISO-2.
    //
    // - Normalise le nom (trim, fallback vers iso2 si vide).
    // - INSERT ... ON DUPLICATE KEY UPDATE pour tolérer les ré-imports.
    // - Méthode transaction-friendly : utilise la Connection fournie.
	// ------------------------------------------------------------
    public void upsert(Connection conn, String iso2, String name) throws SQLException {
    	String safeName = (name == null) ? "" : name.trim();
    	if (safeName.isEmpty()) safeName = iso2; // fallback

        String sql = """
            INSERT INTO Countries (iso_2, name)
            VALUES (?, ?)
            ON DUPLICATE KEY UPDATE
                name = VALUES(name)
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, iso2);
            ps.setString(2, safeName);
            ps.executeUpdate();
        }
    }
    
	// ------------------------------------------------------------
    // Upsert V2: Surcharge convenience : upsert autonome d’un Country.
    //
    // - Normalise le nom (fallback vers iso2 si vide).
    // - Ouvre/ferme automatiquement une Connection.
    // - Log debug pour traçabilité en import batch.
	// ------------------------------------------------------------
    public void upsert(Country country) throws SQLException {
    	
    	String safeName = (country.getName() == null) ? "" : country.getName().trim();
    	if (safeName.isEmpty()) {
    	    safeName = country.getIso2();            // fallback simple & stable
    	}

    	
        String sql = """
            INSERT INTO Countries (iso_2, name)
            VALUES (?, ?)
            ON DUPLICATE KEY UPDATE
                name = VALUES(name)
            """;

        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, country.getIso2());
            ps.setString(2, safeName);

            ps.executeUpdate();
            Log.debug("Country upserted: %s", country.getIso2());
        }
    }

	// ------------------------------------------------------------
    // Link Movie Country : Crée le lien entre un film et un pays dans Movie_Countries.
    //
    // - Utilise INSERT IGNORE pour éviter les doublons.
    // - isOriginal indique si le pays doit être marqué comme “original” dans la relation.
    // - Méthode transaction-friendly : utilise la Connection fournie.
	// ------------------------------------------------------------
    public void linkMovieCountry(Connection conn, long movieId, String iso2, boolean isOriginal) throws SQLException {
        String sql = """
            INSERT IGNORE INTO Movie_Countries (movie_id, countries_id, is_original)
            VALUES (?, ?, ?)
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, movieId);
            ps.setString(2, iso2);
            ps.setBoolean(3, isOriginal);
            ps.executeUpdate();
        }
    }

	// ------------------------------------------------------------
    // Upsert Countries and Links : Upsert en chaîne des pays de production d’un film (TMDb) et création des liens.
    //
    // Comportement :
    //  - Ignore liste null/vide.
    //  - Skip les entrées invalides (null ou ISO-2 vide).
    //  - Upsert chaque pays avant de créer le lien.
    //  - isOriginal fixé à false : “production country” ≠ origine audio/langue.
    //
    // Méthode transaction-friendly : utilise la Connection fournie.
	// ------------------------------------------------------------
    public void upsertCountriesAndLinks(
            Connection conn,
            long movieId,
            List<TmdbProductionCountryDto> countries
    ) throws SQLException {
        if (countries == null || countries.isEmpty()) return;

        for (TmdbProductionCountryDto c : countries) {
            if (c == null) continue;
            String iso2 = c.getIso31661();
            if (iso2 == null || iso2.isBlank()) continue;

            upsert(conn, iso2, c.getEnglishName());
            linkMovieCountry(conn, movieId, iso2, false); // "production country" ≠ "original" audio/lang, donc false
        }
    }
}
