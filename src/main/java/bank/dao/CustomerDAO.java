package bank.dao;

import bank.model.Customer;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** CRUD for customers (and their login credentials). */
public class CustomerDAO {
    private static final String COLUMNS =
            "c.customer_id, c.user_id, u.username_hash, u.password_hash, c.first_name, c.surname, "
                    + "c.address, c.phone, c.id_number, c.company_name, c.company_address";
    private static final String FROM = " FROM customers c JOIN users u ON u.user_id = c.user_id ";

    private final Database db;
    private final UserDAO userDAO;

    public CustomerDAO(Database db, UserDAO userDAO) {
        this.db = db;
        this.userDAO = userDAO;
    }

    public String nextCustomerId() {
        return db.query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT NEXT VALUE FOR customer_seq");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                return "C" + rs.getLong(1);
            }
        });
    }

    /** CREATE: stores the credentials and the customer profile together, or neither. */
    public void insert(Customer customer) {
        int userId = db.transaction(c -> {
            int id = userDAO.insert(c, customer.getUsernameHash(), customer.getPasswordHash(), "CUSTOMER");
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO customers (customer_id, user_id, first_name, surname, address, phone, "
                            + "id_number, company_name, company_address) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, customer.getCustomerId());
                ps.setInt(2, id);
                ps.setString(3, customer.getFirstName());
                ps.setString(4, customer.getSurname());
                ps.setString(5, customer.getAddress());
                ps.setString(6, customer.getPhone());
                ps.setString(7, customer.getIdNumber());
                ps.setString(8, customer.getCompanyName());
                ps.setString(9, customer.getCompanyAddress());
                ps.executeUpdate();
            }
            return id;
        });
        customer.setUserId(userId);
    }

    /** READ: loads the profile that belongs to a login. */
    public Optional<Customer> findByUserId(int userId) {
        return findOne("WHERE c.user_id = ?", ps -> ps.setInt(1, userId));
    }

    public Optional<Customer> findById(String customerId) {
        return findOne("WHERE c.customer_id = ?", ps -> ps.setString(1, customerId));
    }

    public boolean idNumberExists(String idNumber) {
        return findOne("WHERE c.id_number = ?", ps -> ps.setString(1, idNumber)).isPresent();
    }

    public List<Customer> findAll() {
        return db.query(c -> {
            List<Customer> list = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS + FROM + "ORDER BY c.customer_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
            return list;
        });
    }

    /** UPDATE: contact details only (identity and credentials never change here). */
    public void updateContact(String customerId, String address, String phone) {
        db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE customers SET address = ?, phone = ? WHERE customer_id = ?")) {
                ps.setString(1, address);
                ps.setString(2, phone);
                ps.setString(3, customerId);
                return ps.executeUpdate();
            }
        });
    }

    @FunctionalInterface
    private interface Binder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    private Optional<Customer> findOne(String where, Binder binder) {
        return db.query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT " + COLUMNS + FROM + where)) {
                binder.bind(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.<Customer>empty();
                }
            }
        });
    }

    private static Customer map(ResultSet rs) throws SQLException {
        return new Customer(rs.getInt("user_id"), rs.getString("username_hash"), rs.getString("password_hash"),
                rs.getString("customer_id"), rs.getString("first_name"), rs.getString("surname"),
                rs.getString("address"), rs.getString("phone"), rs.getString("id_number"),
                rs.getString("company_name"), rs.getString("company_address"));
    }
}