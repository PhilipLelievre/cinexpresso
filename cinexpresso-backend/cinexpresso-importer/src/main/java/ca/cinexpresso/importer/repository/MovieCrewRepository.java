package ca.cinexpresso.importer.repository;

import ca.cinexpresso.importer.db.Database;

import java.sql.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class MovieCrewRepository {

    public MovieCrewRepository() {}

    public void insertIfNotExists(
            Connection conn,
            long movieId,
            long personId,
            long jobId
    ) throws SQLException {

        String sql = """
                INSERT IGNORE INTO Movie_Crews
                    (movie_id, person_id, job_id)
                VALUES (?, ?, ?)
                """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, movieId);
            ps.setLong(2, personId);
            ps.setLong(3, jobId);
            ps.executeUpdate();
        }
    }

    public void insertIfNotExists(long movieId, long personId, long jobId)
            throws SQLException {

        try (Connection conn = Database.getConnection()) {
            insertIfNotExists(conn, movieId, personId, jobId);
        }
    }
}

