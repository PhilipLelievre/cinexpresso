package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.db.Database;

import java.sql.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

public class MovieCastRepository {

    public MovieCastRepository() {}

    public void insertIfNotExists(
            Connection conn,
            long movieId,
            long personId,
            String characterName,
            Integer castOrder
    ) throws SQLException {

        String sql = """
                INSERT IGNORE INTO Movie_Casts
                    (movie_id, person_id, character_name, cast_order)
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, movieId);
            ps.setLong(2, personId);
            ps.setString(3, characterName);
            if (castOrder == null) ps.setNull(4, Types.SMALLINT);
            else ps.setInt(4, castOrder);

            ps.executeUpdate();
        }
    }

    public void insertIfNotExists(
            long movieId,
            long personId,
            String characterName,
            Integer castOrder
    ) throws SQLException {

        try (Connection conn = Database.getConnection()) {
            insertIfNotExists(conn, movieId, personId, characterName, castOrder);
        }
    }
}

