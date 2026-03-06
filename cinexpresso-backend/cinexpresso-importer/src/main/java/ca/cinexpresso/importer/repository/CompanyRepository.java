package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.models.ProductionCompany;
import ca.cinexpresso.importer.tmdb.dto.TmdbProductionCompanyDto;

import java.sql.*;
import java.util.List;

// CompanyRepository : Repository JDBC pour la table Production_Companies.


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

// Spécifique à Production_Companies :
//	- Upsert idempotent des compagnies (tmdb_id unique) avec support d’un parent (parent_comp_id).
//	- Permet d’insérer les liens film <-> compagnies via la table Movie_Companies (INSERT IGNORE).
//	- Supporte l’import en plusieurs passes (upsert parent, puis enfant).

public class CompanyRepository {

    public CompanyRepository() {}

	// ------------------------------------------------------------
    // Find ID By Tmdb ID : Retourne l’identifiant interne (company_id) associé à un tmdb_id.
    //
    // - Méthode transaction-friendly : utilise la Connection fournie (ne la ferme pas).
    // - Retourne null si absent.
	// ------------------------------------------------------------
    public Integer findIdByTmdbId(Connection conn, int tmdbId) throws SQLException {
        String sql = "SELECT company_id FROM Production_Companies WHERE tmdb_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
        	ps.setInt(1, tmdbId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("company_id");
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
    // Upsert From Tmdb V1 : Upsert d’une compagnie à partir du DTO TMDb.
    //
    // Détails :
    //  - Valide dto non-null.
    //  - Si parent_company est présent : upsert d’abord le parent (si nom non vide) afin d’obtenir parent_comp_id, 
    //	  puis upsert de la compagnie courante.
    //  - Retourne company_id interne.
	// ------------------------------------------------------------
    public int upsertFromTmdb(Connection conn, TmdbProductionCompanyDto dto) throws SQLException {
        if (dto == null) throw new IllegalArgumentException("TmdbProductionCompanyDto is null");

        Integer parentCompanyId = null;

        // parent_company: upsert parent first (if present)
        TmdbProductionCompanyDto.ParentCompanyDto parent = dto.getParentCompany();
        if (parent != null && parent.id() > 0) {
            if (parent.name() != null && !parent.name().isBlank()) {
                parentCompanyId = upsertFromTmdb(conn, parent.id(), parent.name(), null, null, null, null, null);
            } else {
                Log.warn("Skip parent company tmdb_id=%d (blank name)", parent.id());
            }
        }


        return upsertFromTmdb(
        		conn,
                dto.getId(),
                dto.getName(),
                dto.getOriginCountry(),
                dto.getLogoPath(),
                dto.getHomepage(),
                dto.getHeadquarters(),
                parentCompanyId
        );
    }
    
    public int upsertFromTmdb(TmdbProductionCompanyDto dto) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return upsertFromTmdb(conn, dto);
        }
    }

	// ------------------------------------------------------------
    // Upsert From Tmdb V2 : Upsert “complet” d’une compagnie (forme normalisée).
    //
    // - INSERT ... ON DUPLICATE KEY UPDATE (idempotent, ré-import safe).
    // - Gère les champs optionnels (originCountryId, homepage, headquarters, parentCompId).
    // - Retourne company_id interne.
    // - Fallback : en cas d’UPDATE sans generated key, re-lookup via tmdb_id.
	// ------------------------------------------------------------
    public int upsertFromTmdb(Connection conn,
            int tmdbId,
            String name,
            String originCountryId,
            String logoPath,
            String homepage,
            String headquarters,
            Integer parentCompId
    ) throws SQLException {

        String sql = """
            INSERT INTO Production_Companies (
                tmdb_id,
                name,
                origin_country_id,
                logo_path,
                homepage,
                headquarters,
                parent_comp_id
            )
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                name = VALUES(name),
                origin_country_id = VALUES(origin_country_id),
                logo_path = VALUES(logo_path),
                homepage = VALUES(homepage),
                headquarters = VALUES(headquarters),
                parent_comp_id = VALUES(parent_comp_id)
            """;

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, tmdbId);
            ps.setString(2, name);

            if (originCountryId != null && !originCountryId.isBlank()) {
                ps.setString(3, originCountryId);
            } else {
                ps.setNull(3, Types.CHAR);
            }

            ps.setString(4, logoPath);

            if (homepage != null && !homepage.isBlank()) {
                ps.setString(5, homepage);
            } else {
                ps.setNull(5, Types.VARCHAR);
            }

            if (headquarters != null && !headquarters.isBlank()) {
                ps.setString(6, headquarters);
            } else {
                ps.setNull(6, Types.VARCHAR);
            }

            if (parentCompId != null) {
                ps.setInt(7, parentCompId);
            } else {
                ps.setNull(7, Types.INTEGER);
            }

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    Log.info("Company inserted: company_id=%d, tmdb_id=%d", id, tmdbId);
                    return id;
                }
            }

            Integer existing = findIdByTmdbId(conn, tmdbId);
            if (existing != null) return existing;

            throw new SQLException("Failed to upsert Production_Companies for tmdb_id=" + tmdbId);
        }
    }
    
    // Sans Connection (wrapper)
    public int upsertFromTmdb(
            int tmdbId,
            String name,
            String originCountryId,
            String logoPath,
            String homepage,
            String headquarters,
            Integer parentCompId
    ) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return upsertFromTmdb(conn, tmdbId, name, originCountryId, logoPath, homepage, headquarters, parentCompId);
        }
    }

	// ------------------------------------------------------------
    // Upsert Companies and Links : Upsert en batch des compagnies associées à un film et création des liens.
    //
    // Comportement :
    //  - Ignore la liste si null/vide.
    //  - Skip les compagnies invalides (null ou nom vide) sans interrompre le batch.
    //  - Upsert chaque compagnie pour obtenir son company_id interne.
    //  - Ajoute le lien (movie_id, company_id) via INSERT IGNORE (évite doublons).
    //  - Exécute le linking en batch (addBatch/executeBatch) pour performance.
    //
    // Méthode transaction-friendly : utilise la Connection fournie.
	// ------------------------------------------------------------
    public void upsertCompaniesAndLinks(Connection conn, int movieId, List<TmdbProductionCompanyDto> companies) throws SQLException {
        if (companies == null || companies.isEmpty()) return;

        String linkSql = "INSERT IGNORE INTO Movie_Companies (movie_id, company_id) VALUES (?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(linkSql)) {
        	for (TmdbProductionCompanyDto c : companies) {
        	    if (c == null) continue;

        	    if (c.getName() == null || c.getName().isBlank()) {
        	        Log.warn("Skip company tmdb_id=%d (blank name)", c.getId());
        	        continue; // PAS return
        	    }

        	    int companyId = upsertFromTmdb(conn, c);
        	    ps.setInt(1, movieId);
        	    ps.setInt(2, companyId);
        	    ps.addBatch();
        	}

            ps.executeBatch();
        } 

    }
}
