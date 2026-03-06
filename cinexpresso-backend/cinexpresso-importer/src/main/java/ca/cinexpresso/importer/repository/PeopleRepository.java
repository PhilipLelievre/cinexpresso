package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;
import ca.cinexpresso.importer.tmdb.dto.TmdbCastMember;
import ca.cinexpresso.importer.tmdb.dto.TmdbCrewMember;

import java.math.BigDecimal;
import java.sql.*;
import ca.cinexpresso.importer.models.PersonRef;
import java.util.ArrayList;
import java.util.List;
import ca.cinexpresso.importer.tmdb.dto.TmdbPersonDetailsDto;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// PeopleRepository : Repository JDBC pour la table Peoples.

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

// Spécifique à la table Peoples :
//	- Upsert “basic” (cast/crew) à partir des objets TMDb (id, nom, genre, profile_path).
//	- Utilise un upsert idempotent (ON DUPLICATE KEY UPDATE) et retourne toujours person_id 
//	  (via LAST_INSERT_ID(person_id)) pour simplifier le pipeline d’import.
//	- Supporte l’enrichissement progressif des détails (birthday, biography, etc.) :
//	  ne met à jour que si des champs sont manquants / vides.
//	- Gère les “also known as” via insertion batch dans People_AlternativeNames.
//	- Normalise l’IMDB id (nm####) pour accepter des formats bruts ou des URLs.

public class PeopleRepository {
	
	// Pattern Regex permettant d’extraire un identifiant IMDB valide de personne au format :
	// nm######## (1 à 12 chiffres)
	// Utilisé pour nettoyer des valeurs provenant de TMDb (URL complète, string brute..).
    private static final Pattern IMDB_PERSON_ID =
            Pattern.compile("\\b(nm\\d{1,12})\\b");

    public PeopleRepository() {
    }

	// ------------------------------------------------------------
    // Find ID by Tmdb ID : Retourne l’identifiant interne (person_id) associé à un tmdb_id.
    // 
    // Détails :
    //  - Méthode transaction-friendly : utilise la Connection fournie (ne la ferme pas).
    //  - Retourne null si aucune entrée correspondante.
	// ------------------------------------------------------------
    private Long findIdByTmdbId(Connection conn, int tmdbId) throws SQLException {
        String sql = "SELECT person_id FROM Peoples WHERE tmdb_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, tmdbId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("person_id") : null;
            }
        }
    }
    
    // Surcharge convenience : ouvre/ferme automatiquement une Connection.
    // À utiliser hors contexte transactionnel explicite.
    private Long findIdByTmdbId(int tmdbId) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return findIdByTmdbId(conn, tmdbId);
        }
    }

	// ------------------------------------------------------------
    // Insert Person : Insère une nouvelle personne dans Peoples.
    // 
    // Détails :
    // 	- Utilisé pour une insertion directe sans logique d’upsert.
    //  - Retourne la clé primaire générée (person_id).
    //  - Lance une SQLException si la clé générée ne peut être récupérée.
	// ------------------------------------------------------------
    private long insertPerson(
            int tmdbId, String name, String originalName,
            Integer gender, String profilePath
    ) throws SQLException {

        String sql = """
                INSERT INTO Peoples (tmdb_id, name, original_name, gender, profile_path)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection conn = Database.getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, tmdbId);
            ps.setString(2, name);
            ps.setString(3, originalName);
            if (gender == null) ps.setNull(4, Types.TINYINT);
            else ps.setInt(4, gender);
            ps.setString(5, profilePath);

            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) return rs.getLong(1);
            }
        }
        throw new SQLException("Failed to insert person tmdb_id=" + tmdbId);
    }

	// ------------------------------------------------------------
    // Update Basic Info : Met à jour les champs de base d’une personne à partir du tmdb_id.
    // 
    // Détails :
    //  - Écrase les valeurs existantes.
    //  - Utilisé pour synchronisation simple hors logique d’upsert.
	// ------------------------------------------------------------
    private void updateBasicInfo(
            int tmdbId, String name, String originalName,
            Integer gender, String profilePath
    ) throws SQLException {

        String sql = """
                UPDATE Peoples
                SET name = ?, original_name = ?, gender = ?, profile_path = ?
                WHERE tmdb_id = ?
                """;

        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, name);
            ps.setString(2, originalName);
            if (gender == null) ps.setNull(3, Types.TINYINT);
            else ps.setInt(3, gender);
            ps.setString(4, profilePath);
            ps.setInt(5, tmdbId);

            ps.executeUpdate();
        }
    }
    
	// ------------------------------------------------------------
    // Upsert Basic From Tmdb : Upsert idempotent des informations de base d’une personne depuis TMDb.
    // 
    // Détails :
    // 	- Insère si absent
    //  - Met à jour si déjà présent (ON DUPLICATE KEY UPDATE).
    //  - Utilise LAST_INSERT_ID(person_id) afin de toujours récupérer l’identifiant interne, même en cas d’UPDATE.
    //  - Garantit un person_id valide pour le pipeline d’import (cast/crew).
	// ------------------------------------------------------------
    private long upsertBasicFromTmdb(
    		Connection conn,
            int tmdbId,
            String name,
            String originalName,
            Integer gender,
            String profilePath
    ) throws SQLException {

        if (tmdbId <= 0) {
            Log.warn("Skip people (invalid tmdb_id=%d)", tmdbId);
            return 0L;
        }

    	
    	String safeName = (name == null) ? "" : name.trim();
    	if (safeName.isEmpty()) {
    	    safeName = (originalName == null) ? "" : originalName.trim();
    	    if (safeName.isEmpty()) safeName = "Unknown";
    	}

    	String safeOriginalName = (originalName == null || originalName.isBlank())
    	        ? null
    	        : originalName.trim();


    	String sql = """
    		    INSERT INTO Peoples (tmdb_id, name, original_name, gender, profile_path)
    		    VALUES (?, ?, ?, ?, ?)
    		    ON DUPLICATE KEY UPDATE
    		        name = VALUES(name),
    		        original_name = VALUES(original_name),
    		        gender = VALUES(gender),
    		        profile_path = VALUES(profile_path),
    		        person_id = LAST_INSERT_ID(person_id)
    		    """;

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
        	
        	ps.setInt(1, tmdbId);
        	ps.setString(2, safeName);
        	ps.setString(3, safeOriginalName);

            if (gender == null) ps.setNull(4, Types.TINYINT);
            else ps.setInt(4, gender);

            ps.setString(5, profilePath);

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getLong(1);
            }

            Long existing = findIdByTmdbId(conn, tmdbId);
            if (existing != null) return existing;

            throw new SQLException("Failed to upsert Peoples tmdb_id=" + tmdbId);
        }
    }

	// ------------------------------------------------------------
    // Upsert Cast : Upsert d’un membre du cast à partir du DTO TMDb.
    // 
    // Détails :
    //  - Délègue à upsertBasicFromTmdb.
    //  - Retourne le person_id interne.
	// ------------------------------------------------------------
    public long upsertCast(Connection conn, TmdbCastMember cast) throws SQLException {
        return upsertBasicFromTmdb(
                conn,
                cast.id(),
                cast.name(),
                cast.originalName(),
                cast.gender(),
                cast.profilePath()
        );
    }
    
    public long upsertCast(TmdbCastMember cast) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return upsertCast(conn, cast);
        }
    }

	// ------------------------------------------------------------
    // Upsert Crew : Upsert d’un membre du crew à partir du DTO TMDb.
    //
    // Détails :
    //  - Délègue à upsertBasicFromTmdb.
    //  - Retourne le person_id interne.
	// ------------------------------------------------------------
    public long upsertCrew(Connection conn, TmdbCrewMember crew) throws SQLException {
        return upsertBasicFromTmdb(
                conn,
                crew.id(),
                crew.name(),
                crew.originalName(),
                crew.gender(),
                crew.profilePath()
        );
    }
    
    public long upsertCrew(TmdbCrewMember crew) throws SQLException {
        try (Connection conn = Database.getConnection()) {
            return upsertCrew(conn, crew);
        }
    }
    
	// ------------------------------------------------------------
    // Upsert Alternative Names : Insère en batch les noms alternatifs (AKA) d’une personne.
    // 
    // Détails :
    //  - Utilise INSERT IGNORE afin d’éviter les doublons.
    //  - Ignore les valeurs nulles ou vides.
    //  - Méthode non transactionnelle (ouvre/ferme sa propre Connection).
	// ------------------------------------------------------------
    public void upsertAlternativeNames(int personId, List<String> names) throws SQLException {
        if (names == null || names.isEmpty()) return;

        String sql = "INSERT IGNORE INTO People_AlternativeNames (name, person_id) VALUES (?, ?)";

        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            for (String n : names) {
                if (n == null) continue;
                String name = n.trim();
                if (name.isEmpty()) continue;

                ps.setString(1, name);
                ps.setInt(2, personId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

	// ------------------------------------------------------------
    // Find All Needing Details : Méthode non transactionnelle (ouvre/ferme sa propre Connection).
    // 
    // Détails :
    //  - Sélectionne celles dont certains champs importants sont manquants (birthday, biography, etc).
    //  - Paramètre limit optionnel (<= 0 = pas de limite).
    //  - Utilisé par le pipeline d’import des détails TMDb.
	// ------------------------------------------------------------
    public List<PersonRef> findAllNeedingDetails(int limit) throws SQLException {
        String sql = """
                SELECT person_id, tmdb_id
                FROM Peoples
                WHERE tmdb_id IS NOT NULL
                  AND (birthday IS NULL OR biography IS NULL OR biography = '')
                ORDER BY person_id ASC
                """ + (limit > 0 ? " LIMIT " + limit : "");

        List<PersonRef> out = new ArrayList<>();

        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                out.add(new PersonRef(
                        rs.getInt("person_id"),
                        rs.getInt("tmdb_id")
                ));
            }
        }
        return out;
    }
    
	// ------------------------------------------------------------
    // Update Details From Tmdb : Met à jour les champs détaillés d’une personne à partir du DTO TMDb.
    // 
    // Comportement : 
    //  - Écrit uniquement si certains champs sont absents ou incomplets.
    //  - Utilise COALESCE(...) afin de ne pas écraser des valeurs existantes par null.
    //  - Normalise l’identifiant IMDB.
    //  - Insère également les noms alternatifs (AKA) en batch.
    //	- Méthode autonome (ouvre/ferme sa propre Connection).
	// ------------------------------------------------------------
    public void updateDetailsFromTmdb(int personId, TmdbPersonDetailsDto dto) throws SQLException {

    	String sql = """
    	        UPDATE Peoples
    	        SET
    	            birthday = ?,
    	            deathday = ?,
    	            biography = ?,
    	            profile_path = COALESCE(?, profile_path),
    	            original_name = COALESCE(?, original_name),
    	            gender = COALESCE(?, gender),
    	            place_of_birth = COALESCE(?, place_of_birth),
    	            homepage = COALESCE(?, homepage),
    	            known_for_department = COALESCE(?, known_for_department),
    	            popularity = COALESCE(?, popularity),
    	            imdb_id = COALESCE(?, imdb_id)
    	        WHERE person_id = ?
    	          AND (
    	              birthday IS NULL OR biography IS NULL OR biography = ''
    	              OR profile_path IS NULL OR place_of_birth IS NULL OR homepage IS NULL
    	              OR known_for_department IS NULL OR popularity IS NULL OR imdb_id IS NULL
    	          )
    	        """;

        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            // birthday / deathday (TMDb retourne "" ou null)
            if (dto.getBirthday() == null || dto.getBirthday().isBlank()) ps.setNull(1, Types.DATE);
            else ps.setDate(1, Date.valueOf(dto.getBirthday()));

            if (dto.getDeathday() == null || dto.getDeathday().isBlank()) ps.setNull(2, Types.DATE);
            else ps.setDate(2, Date.valueOf(dto.getDeathday()));

            // biography
            String bio = dto.getBiography();
            if (bio == null || bio.isBlank()) ps.setNull(3, Types.LONGVARCHAR);
            else ps.setString(3, bio);

            // 4 profile_path
            ps.setString(4, dto.getProfilePath());

            // 5 original_name
            ps.setString(5, dto.getOriginalName());

            // 6 gender
            if (dto.getGender() == null) ps.setNull(6, Types.TINYINT);
            else ps.setInt(6, dto.getGender());

            // 7 place_of_birth
            ps.setString(7, dto.getPlaceOfBirth());

            // 8 homepage
            ps.setString(8, dto.getHomepage());

            // 9 known_for_department
            ps.setString(9, dto.getKnownForDepartment());

            // 10 popularity (DECIMAL)
            if (dto.getPopularity() != null) ps.setBigDecimal(10, BigDecimal.valueOf(dto.getPopularity()));
            else ps.setNull(10, Types.DECIMAL);

            // 11 imdb_id
            String imdb = normalizeImdbPersonId(dto.getImdbId());
            if (imdb != null)
                ps.setString(11, imdb);
            else
                ps.setNull(11, Types.CHAR);


            // 12 person_id
            ps.setInt(12, personId);

            ps.executeUpdate();
            
            // AKA
            upsertAlternativeNames(personId, dto.getAlsoKnownAs());
        }
    }
    
	// ------------------------------------------------------------
    // Normalize IMDB Person ID : Normalise un identifiant IMDB de personne.
    // 
    // Détails :
    //  - Retourne directement la valeur si déjà au format nm########.
    //  - Tente d’extraire un identifiant valide à partir d’une URL ou d’une chaîne bruitée.
    //  - Retourne null si aucun identifiant valide n’est détecté.
	// ------------------------------------------------------------
    private static String normalizeImdbPersonId(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;

        // déjà clean
        if (s.matches("^nm\\d{1,12}$")) return s;

        // URL ou string weird → extraire nm####
        Matcher m = IMDB_PERSON_ID.matcher(s);
        if (m.find()) return m.group(1);

        return null;
    }

    
}
