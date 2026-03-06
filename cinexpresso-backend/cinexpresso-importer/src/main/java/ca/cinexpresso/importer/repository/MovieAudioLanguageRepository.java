package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;

import java.sql.*;

// MovieAudioLanguageRepository : Repository JDBC pour la table Movie_Audio_Languages.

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

// Spécifique à Movie_Audio_Languages :
//	- Implémente un upsert idempotent basé sur la clé unique (movie_id, language_id).
//	- Permet de synchroniser le statut is_primary lors des ré-imports.

public class MovieAudioLanguageRepository {


    public MovieAudioLanguageRepository() {
    }

    // ------------------------------------------------------------
    // Insert If Not Exists : Upsert d’un lien film <-> langue audio.
    //
    // Comportement :
    //  - INSERT si le lien n’existe pas.
    //  - UPDATE du champ is_primary si déjà présent.
    //  - Idempotent : supporte les ré-imports sans créer de doublons.
    //
    // Notes :
    //  - Ouvre/ferme automatiquement une Connection.
    //  - Log debug pour traçabilité en import batch.
    // ------------------------------------------------------------
    public void insertIfNotExists(int movieId, String langId, boolean primary) throws SQLException {
        String sql = """
            INSERT INTO Movie_Audio_Languages (movie_id, language_id, is_primary)
            VALUES (?, ?, ?)
            ON DUPLICATE KEY UPDATE
                is_primary = VALUES(is_primary)
            """;

        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, movieId);
            ps.setString(2, langId);
            ps.setBoolean(3, primary);

            ps.executeUpdate();
            Log.debug("Movie_Audio_Language upserted: movie_id=%d, lang=%s, primary=%s",
                      movieId, langId, primary);
        }
    }
}
