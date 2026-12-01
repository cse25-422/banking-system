package bank.dao;

import bank.model.Account;
import bank.model.AccountDirectory;
import bank.model.AccountFactory;
import bank.model.AccountType;
import bank.model.ChequeAccount;
import bank.model.Transaction;
import bank.model.TransactionType;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** CRUD for accounts. Also implements AccountDirectory so staff searches reach the database. */
public class AccountDAO implements AccountDirectory {
    private static final String SELECT =
            "SELECT a.account_number, a.customer_id, a.account_type, a.balance, a.date_opened, a.branch, "
                    + "a.employer_name, a.employer_address, a.overdraft_limit, c.first_name, c.surname "
                    + "FROM accounts a JOIN customers c ON c.customer_id = a.customer_id ";

    private final Database db;
    private final TransactionDAO transactionDAO;

    public AccountDAO(Database db, TransactionDAO transactionDAO) {
        this.db = db;
        this.transactionDAO = transactionDAO;
    }

    public String nextAccountNumber() {
        return db.query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT NEXT VALUE FOR account_seq");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                return String.valueOf(rs.getLong(1));
            }
        });
    }

    /** CREATE (own transaction). */
    public void insert(Account account) {
        db.transaction(c -> {
            insert(c, account);
            return null;
        });
    }

    /** CREATE inside the caller's transaction; also stores any transactions already recorded on it. */
    public void insert(Connection c, Account account) throws SQLException {
        // The row is created with the balance as it stands now; its transactions are stored below.
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO accounts (account_number, customer_id, account_type, balance, date_opened, branch, "
                        + "employer_name, employer_address, overdraft_limit) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, account.getAccountNumber());
            ps.setString(2, account.getCustomerId());
            ps.setString(3, account.getType().name());
            ps.setBigDecimal(4, account.getBalance());
            ps.setDate(5, Date.valueOf(account.getDateOpened()));
            ps.setString(6, account.getBranch());
            if (account instanceof ChequeAccount cheque) {
                ps.setString(7, cheque.getEmployerName());
                ps.setString(8, cheque.getEmployerAddress());
                ps.setBigDecimal(9, cheque.getOverdraftLimit());
            } else {
                ps.setString(7, "");
                ps.setString(8, "");
                ps.setBigDecimal(9, BigDecimal.ZERO);
            }
            ps.executeUpdate();
        }
        for (Transaction t : account.getTransactions()) {
            transactionDAO.insert(c, t);
        }
    }

    /** READ one account (without its history). */
    public Optional<Account> findByNumber(String accountNumber) {
        List<Account> found = select("WHERE a.account_number = ?", ps -> ps.setString(1, accountNumber));
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    /** READ all accounts held by one customer. */
    public List<Account> findByCustomer(String customerId) {
        return select("WHERE a.customer_id = ? ORDER BY a.account_number", ps -> ps.setString(1, customerId));
    }

    public List<Account> findAll() {
        return select("ORDER BY a.account_number", ps -> { });
    }

    /** Staff search by exact ID number, exact account number, or part of the customer's name. */
    @Override
    public List<Account> find(String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            return new ArrayList<>();
        }
        String like = "%" + q.toLowerCase() + "%";
        return select("WHERE a.account_number = ? OR c.id_number = ? "
                        + "OR LOWER(c.first_name || ' ' || c.surname) LIKE ? "
                        + "OR LOWER(c.company_name) LIKE ? ORDER BY c.surname, a.account_number",
                ps -> {
                    ps.setString(1, q);
                    ps.setString(2, q);
                    ps.setString(3, like);
                    ps.setString(4, like);
                });
    }

    /**
     * UPDATE: saves the account's last transaction and new balance in ONE database transaction.
     * An optimistic check makes sure nobody else changed the balance in the meantime.
     */
    public void applyTransaction(Account account) {
        db.transaction(c -> {
            applyTransaction(c, account, account.getLastTransaction());
            return null;
        });
    }

    public void applyTransaction(Connection c, Account account, Transaction t) throws SQLException {
        BigDecimal expectedOld = t.getType() == TransactionType.WITHDRAWAL
                ? t.getBalanceAfter().add(t.getAmount())
                : t.getBalanceAfter().subtract(t.getAmount());
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE accounts SET balance = ? WHERE account_number = ? AND balance = ?")) {
            ps.setBigDecimal(1, t.getBalanceAfter());
            ps.setString(2, account.getAccountNumber());
            ps.setBigDecimal(3, expectedOld);
            if (ps.executeUpdate() != 1) {
                throw new DataAccessException("The account was changed by someone else. Please try again.");
            }
        }
        transactionDAO.insert(c, t);
    }

    // ---- interest log: stops an account being paid twice for the same month ----

    public Set<String> findPaidAccounts(YearMonth period) {
        return db.query(c -> {
            Set<String> paid = new HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT account_number FROM interest_log WHERE period = ?")) {
                ps.setString(1, period.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        paid.add(rs.getString(1));
                    }
                }
            }
            return paid;
        });
    }

    public void logInterest(Connection c, String accountNumber, YearMonth period) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO interest_log (account_number, period) VALUES (?, ?)")) {
            ps.setString(1, accountNumber);
            ps.setString(2, period.toString());
            ps.executeUpdate();
        }
    }

    // ---- helpers ----

    @FunctionalInterface
    private interface Binder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    private List<Account> select(String clause, Binder binder) {
        return db.query(c -> {
            List<Account> list = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(SELECT + clause)) {
                binder.bind(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Account account = AccountFactory.create(
                                AccountType.valueOf(rs.getString("account_type")),
                                rs.getString("account_number"), rs.getString("customer_id"),
                                rs.getBigDecimal("balance"), rs.getDate("date_opened").toLocalDate(),
                                rs.getString("branch"), rs.getString("employer_name"),
                                rs.getString("employer_address"), rs.getBigDecimal("overdraft_limit"));
                        account.setOwnerName(rs.getString("first_name") + " " + rs.getString("surname"));
                        list.add(account);
                    }
                }
            }
            return list;
        });
    }
}