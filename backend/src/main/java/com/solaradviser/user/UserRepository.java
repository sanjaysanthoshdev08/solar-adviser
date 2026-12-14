package com.solaradviser.user;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

    private static final RowMapper<User> MAPPER = UserRepository::mapRow;

    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<User> findById(long id) {
        return jdbc.query("SELECT * FROM users WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public Optional<User> findByUsername(String username) {
        return jdbc.query("SELECT * FROM users WHERE lower(username) = lower(?)", MAPPER, username).stream().findFirst();
    }

    public boolean existsByUsername(String username) {
        Boolean exists = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM users WHERE lower(username) = lower(?))", Boolean.class, username);
        return Boolean.TRUE.equals(exists);
    }

    /** Throws DuplicateKeyException if the user name is already taken. */
    public User insert(String username, String name, String passwordHash, Role role) {
        return jdbc.queryForObject(
                "INSERT INTO users (username, name, password_hash, role) VALUES (?, ?, ?, ?) RETURNING *",
                MAPPER, username, name, passwordHash, role.name());
    }

    private static User mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new User(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("name"),
                rs.getString("password_hash"),
                Role.valueOf(rs.getString("role")),
                rs.getBoolean("enabled"),
                rs.getTimestamp("created_at").toInstant());
    }
}
