package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.core.Log;
import ca.cinexpresso.importer.db.Database;

import java.sql.*;

// MovieGenreRTRepository : Repository JDBC pour la table Movie_Genres.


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

// Spécifique à Movie_Genres :
//	- Utilise INSERT IGNORE pour garantir l’idempotence.
//	- Évite la création de doublons grâce à la contrainte unique (movie_id, genre_id).

public class MovieGenreRTRepository {


    public MovieGenreRTRepository() {
    }

    // ------------------------------------------------------------
    // Insert If Not Exists : Insère un lien entre un film et un genre.
    //
    // Comportement :
    //  - INSERT IGNORE : ne crée pas de doublon si le lien existe déjà.
    //  - Idempotent : supporte les ré-imports sans effet secondaire.
    //
    // Notes :
    //  - Ouvre/ferme automatiquement une Connection.
    //  - Log debug pour traçabilité lors des imports batch.
    // ------------------------------------------------------------
    public void insertIfNotExists(int movieId, int genreId) throws SQLException {
        String sql = """
            INSERT IGNORE INTO Movie_Genres (movie_id, genre_id)
            VALUES (?, ?)
            """;

        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, movieId);
            ps.setInt(2, genreId);

            ps.executeUpdate();
            Log.debug("Movie_Genre linked: movie_id=%d, genre_id=%d", movieId, genreId);
        }
    }
}
