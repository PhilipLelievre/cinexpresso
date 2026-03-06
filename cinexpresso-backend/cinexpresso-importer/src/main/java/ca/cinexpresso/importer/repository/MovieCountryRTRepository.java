package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;

import java.sql.*;

// MovieCountryRTRepository : Repository JDBC pour la table Movie_Countries.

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

// Spécifique à Movie_Countries :
//	- Implémente un upsert idempotent basé sur la clé unique (movie_id, countries_id).
//	- Permet de synchroniser le statut is_original lors des ré-imports.

public class MovieCountryRTRepository {

    public MovieCountryRTRepository() {
    }

    // ------------------------------------------------------------
    // Insert If Not Exists : Upsert d’un lien film <-> pays.
    //
    // Comportement :
    //  - INSERT si le lien n’existe pas.
    //  - UPDATE du champ is_original si déjà présent.
    //  - Idempotent : supporte les ré-imports sans créer de doublons.
    //
    // Notes :
    //  - Ouvre/ferme automatiquement une Connection.
    //  - Log debug pour traçabilité en import batch.
    // ------------------------------------------------------------
    public void insertIfNotExists(int movieId, String countryId, boolean isOriginal)
            throws SQLException {

        String sql = """
            INSERT INTO Movie_Countries (movie_id, countries_id, is_original)
            VALUES (?, ?, ?)
            ON DUPLICATE KEY UPDATE
                is_original = VALUES(is_original)
            """;

        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, movieId);
            ps.setString(2, countryId);
            ps.setBoolean(3, isOriginal);

            ps.executeUpdate();
            Log.debug("Movie_Country upserted: movie_id=%d, country=%s, original=%s",
                      movieId, countryId, isOriginal);
        }
    }
}

