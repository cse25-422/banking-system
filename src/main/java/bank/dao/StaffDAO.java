package bank.dao;

import bank.model.Admin;
import bank.model.Role;
import bank.model.Staff;
import bank.model.Teller;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;

/** CRUD for bank employees (tellers and admins). */
public class StaffDAO {
    private final Database db;
    private final UserDAO userDAO;

    public StaffDAO(Database db, UserDAO userDAO) {
        this.db = db;
        this.userDAO = userDAO;
    }

    public String nextStaffId() {
        return db.query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT NEXT VALUE FOR staff_seq");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                return String.format("S%03d", rs.getLong(1));
            }
        });
    }

    public void insert(Staff staff) {
        int userId = db.transaction(c -> {
            int id = userDAO.insert(c, staff.getUsernameHash(), staff.getPasswordHash(), staff.getRole().name());
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO staff (staff_id, user_id, full_name, role) VALUES (?, ?, ?, ?)")) {
                ps.setString(1, staff.getStaffId());
                ps.setInt(2, id);
                ps.setString(3, staff.getFullName());
                ps.setString(4, staff.getRole().name());
                ps.executeUpdate();
            }
            return id;
        });
        staff.setUserId(userId);
    }

    public Optional<Staff> findByUserId(int userId) {
        return db.query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT s.staff_id, s.user_id, s.full_name, s.role, u.username_hash, u.password_hash "
                            + "FROM staff s JOIN users u ON u.user_id = s.user_id WHERE s.user_id = ?")) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.<Staff>empty();
                    }
                    Role role = Role.valueOf(rs.getString("role"));
                    Staff staff = role == Role.ADMIN
                            ? new Admin(userId, rs.getString("username_hash"), rs.getString("password_hash"),
                            rs.getString("staff_id"), rs.getString("full_name"))
                            : new Teller(userId, rs.getString("username_hash"), rs.getString("password_hash"),
                            rs.getString("staff_id"), rs.getString("full_name"));
                    return Optional.of(staff);
                }
            }
        });
    }
}