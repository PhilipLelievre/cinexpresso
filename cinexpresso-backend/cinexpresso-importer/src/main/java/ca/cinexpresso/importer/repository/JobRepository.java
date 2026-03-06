package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;

import java.sql.*;

// JobRepository : Repository JDBC pour la table Jobs.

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

// Spécifique à Jobs :
//	- Implémente un pattern get-or-create idempotent.
//	- Garantit un job_id interne unique par (department, name).

public class JobRepository {

    public JobRepository() {
    }
    
	// ------------------------------------------------------------
    // Get or Create Job : Pattern get-or-create pour un Job (department + name).
    //
    // Comportement :
    //  - Valide que le name n’est pas vide.
    //  - Fallback department = "Other" si absent.
    //  - INSERT ... ON DUPLICATE KEY UPDATE avec LAST_INSERT_ID(job_id) afin de toujours récupérer le job_id interne, 
    //	  même en cas d’UPDATE.
    //  - Fallback SELECT en cas d’absence exceptionnelle de generatedKeys.
    //
    // Retourne : job_id interne correspondant au couple (department, name).
    //
    // Méthode transaction-friendly : utilise la Connection fournie.
	// ------------------------------------------------------------
    public long getOrCreateJob(Connection conn, String name, String department) throws SQLException {
        if (name == null || name.isBlank()) throw new SQLException("Job name is blank");
        if (department == null || department.isBlank()) department = "Other";

        String sql = """
            INSERT INTO Jobs (department, name)
            VALUES (?, ?)
            ON DUPLICATE KEY UPDATE
                job_id = LAST_INSERT_ID(job_id)
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, department);
            ps.setString(2, name);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }
        }

        // ultra fallback (devrait jamais arriver)
        String select = "SELECT job_id FROM Jobs WHERE department = ? AND name = ?";
        try (PreparedStatement ps = conn.prepareStatement(select)) {
            ps.setString(1, department);
            ps.setString(2, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getLong("job_id");
            }
        }
        Log.warn("Job not found after insertIgnore: dept=%s name=%s", department, name);
        throw new SQLException("Failed to getOrCreate job=" + department + " / " + name);
    }

    public long getOrCreateJob(String name, String department) throws SQLException {
        try (Connection c = Database.getConnection()) {
            return getOrCreateJob(c, name, department);
        }
    }
}
