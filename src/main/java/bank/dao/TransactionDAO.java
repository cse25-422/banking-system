package bank.dao;

import bank.model.Transaction;
import bank.model.TransactionType;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Transactions are append-only: this class deliberately offers create and read but NO update
 * or delete (NFR: auditability - nobody can reverse or erase a transaction).
 */
public class TransactionDAO {
    private final Database db;

    public TransactionDAO(Database db) {
        this.db = db;
    }

    /** CREATE inside the caller's transaction (so balance + history change together). */
    void insert(Connection c, Transaction t) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO transactions (transaction_id, account_number, tx_type, amount, balance_after, "
                        + "tx_time, note) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, t.getTransactionId());
            ps.setString(2, t.getAccountNumber());
            ps.setString(3, t.getType().name());
            ps.setBigDecimal(4, t.getAmount());
            ps.setBigDecimal(5, t.getBalanceAfter());
            ps.setTimestamp(6, Timestamp.valueOf(t.getTimestamp()));
            ps.setString(7, t.getNote());
            ps.executeUpdate();
        }
    }

    /** READ: the history of one account, newest first. */
    public List<Transaction> findByAccount(String accountNumber) {
        return db.query(c -> {
            List<Transaction> list = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT transaction_id, account_number, tx_type, amount, balance_after, tx_time, note "
                            + "FROM transactions WHERE account_number = ? ORDER BY seq DESC")) {
                ps.setString(1, accountNumber);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new Transaction(rs.getString("transaction_id"), rs.getString("account_number"),
                                TransactionType.valueOf(rs.getString("tx_type")), rs.getBigDecimal("amount"),
                                rs.getBigDecimal("balance_after"), rs.getTimestamp("tx_time").toLocalDateTime(),
                                rs.getString("note")));
                    }
                }
            }
            return list;
        });
    }

    public int countAll() {
        return db.query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM transactions");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        });
    }
}