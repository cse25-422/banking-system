package bank.model;

import java.util.List;

/**
 * ABSTRACTION: any bank employee. Cannot be created directly - a staff member is always a
 * Teller or an Admin. Staff can find accounts and READ histories but can never alter or
 * reverse a transaction (there is simply no such method).
 */
public abstract class Staff extends User {
    protected final String staffId;
    protected final String fullName;

    protected Staff(int userId, String usernameHash, String passwordHash, String staffId, String fullName) {
        super(userId, usernameHash, passwordHash);
        this.staffId = staffId;
        this.fullName = fullName;
    }

    /** Finds accounts by ID number, account number or customer name via the supplied directory. */
    public List<Account> searchAccount(String query, AccountDirectory directory) {
        return directory.find(query);
    }

    /** Read-only access to an account's history. */
    public List<Transaction> viewTransactionHistory(Account account) {
        return account.getTransactions();
    }

    @Override
    public String getDisplayName() {
        return fullName;
    }

    public String getStaffId() { return staffId; }
    public String getFullName() { return fullName; }
}