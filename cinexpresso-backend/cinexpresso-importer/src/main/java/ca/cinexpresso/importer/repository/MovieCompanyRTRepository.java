package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;

import java.sql.*;

// MovieCompanyRTRepository : Repository JDBC pour la table Movie_Companies.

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

// Spécifique à Movie_Companies :
//	- Utilise INSERT IGNORE pour garantir l’idempotence.
//	- Évite la création de doublons grâce à la contrainte unique (movie_id, company_id).

public class MovieCompanyRTRepository {


    public MovieCompanyRTRepository() {
    }

    // ------------------------------------------------------------
    // Insert If Not Exists : Insère un lien entre un film et une compagnie de production.
    //
    // Comportement :
    //  - INSERT IGNORE : ne crée pas de doublon si le lien existe déjà.
    //  - Idempotent : supporte les ré-imports sans effet secondaire.
    //
    // Notes :
    //  - Ouvre/ferme automatiquement une Connection.
    //  - Log debug pour traçabilité lors des imports batch.
    // ------------------------------------------------------------
    public void insertIfNotExists(int movieId, int companyId) throws SQLException {
        String sql = """
            INSERT IGNORE INTO Movie_Companies (movie_id, company_id)
            VALUES (?, ?)
            """;

        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, movieId);
            ps.setInt(2, companyId);

            ps.executeUpdate();
            Log.debug("Movie_Company linked: movie_id=%d, company_id=%d", movieId, companyId);
        }
    }
}
