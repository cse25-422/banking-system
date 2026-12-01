package bank.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/** CRUD for the credentials table shared by customers and staff. */
public class UserDAO {

    /** A row of the users table. */
    public record UserRow(int userId, String usernameHash, String passwordHash, String role) { }

    private final Database db;

    public UserDAO(Database db) {
        this.db = db;
    }

    /** Inserts credentials inside the caller's transaction and returns the generated user id. */
    int insert(Connection c, String usernameHash, String passwordHash, String role) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO users (username_hash, password_hash, role) VALUES (?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, usernameHash);
            ps.setString(2, passwordHash);
            ps.setString(3, role);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public Optional<UserRow> findByUsernameHash(String usernameHash) {
        return db.query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT user_id, username_hash, password_hash, role FROM users WHERE username_hash = ?")) {
                ps.setString(1, usernameHash);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.<UserRow>empty();
                    }
                    return Optional.of(new UserRow(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4)));
                }
            }
        });
    }

    public boolean usernameExists(String usernameHash) {
        return findByUsernameHash(usernameHash).isPresent();
    }
}
