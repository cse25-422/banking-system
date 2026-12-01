package bank.dao;

import bank.model.AccountRequest;
import bank.model.AccountType;
import bank.model.RequestStatus;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** CRUD for account-opening requests awaiting (or past) admin review. */
public class AccountRequestDAO {
    private static final String SELECT =
            "SELECT r.request_id, r.customer_id, r.account_type, r.initial_deposit, r.employer_name, "
                    + "r.employer_address, r.status, r.requested_at, r.reviewed_by, r.reviewed_at, r.reason, "
                    + "c.first_name, c.surname FROM account_requests r "
                    + "JOIN customers c ON c.customer_id = r.customer_id ";

    private final Database db;

    public AccountRequestDAO(Database db) {
        this.db = db;
    }

    public void insert(AccountRequest request) {
        db.transaction(c -> {
            insert(c, request);
            return null;
        });
    }

    public void insert(Connection c, AccountRequest r) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO account_requests (customer_id, account_type, initial_deposit, employer_name, "
                        + "employer_address, status, requested_at, reason) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, r.getCustomerId());
            ps.setString(2, r.getAccountType().name());
            ps.setBigDecimal(3, r.getInitialDeposit());
            ps.setString(4, r.getEmployerName());
            ps.setString(5, r.getEmployerAddress());
            ps.setString(6, r.getStatus().name());
            ps.setTimestamp(7, Timestamp.valueOf(r.getRequestedAt()));
            ps.setString(8, r.getReason());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    r.setRequestId(keys.getInt(1));
                }
            }
        }
    }

    public Optional<AccountRequest> findById(int requestId) {
        List<AccountRequest> list = select("WHERE r.request_id = ?", ps -> ps.setInt(1, requestId));
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public List<AccountRequest> findPending() {
        return select("WHERE r.status = 'PENDING' ORDER BY r.requested_at, r.request_id", ps -> { });
    }

    public List<AccountRequest> findByCustomer(String customerId) {
        return select("WHERE r.customer_id = ? ORDER BY r.request_id DESC", ps -> ps.setString(1, customerId));
    }

    /** UPDATE inside the caller's transaction: records the admin's decision. */
    public void updateReview(Connection c, AccountRequest r) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE account_requests SET status = ?, reviewed_by = ?, reviewed_at = ?, reason = ? "
                        + "WHERE request_id = ? AND status = 'PENDING'")) {
            ps.setString(1, r.getStatus().name());
            ps.setString(2, r.getReviewedBy());
            ps.setTimestamp(3, Timestamp.valueOf(r.getReviewedAt()));
            ps.setString(4, r.getReason());
            ps.setInt(5, r.getRequestId());
            if (ps.executeUpdate() != 1) {
                throw new DataAccessException("This request has already been reviewed.");
            }
        }
    }

    @FunctionalInterface
    private interface Binder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    private List<AccountRequest> select(String clause, Binder binder) {
        return db.query(c -> {
            List<AccountRequest> list = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(SELECT + clause)) {
                binder.bind(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Timestamp reviewedAt = rs.getTimestamp("reviewed_at");
                        AccountRequest r = new AccountRequest(rs.getInt("request_id"), rs.getString("customer_id"),
                                AccountType.valueOf(rs.getString("account_type")), rs.getBigDecimal("initial_deposit"),
                                rs.getString("employer_name"), rs.getString("employer_address"),
                                RequestStatus.valueOf(rs.getString("status")),
                                rs.getTimestamp("requested_at").toLocalDateTime(), rs.getString("reviewed_by"),
                                reviewedAt == null ? null : reviewedAt.toLocalDateTime(), rs.getString("reason"));
                        r.setCustomerName(rs.getString("first_name") + " " + rs.getString("surname"));
                        list.add(r);
                    }
                }
            }
            return list;
        });
    }
}