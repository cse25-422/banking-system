package bank.model;

import bank.util.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ABSTRACTION: the common state and behaviour of every account. Never instantiated directly.
 * ENCAPSULATION: all state is private/protected; changes go through deposit()/withdraw().
 * An account cannot exist without a holder, so the customerId is mandatory.
 * COMPOSITION: an Account owns its Transactions - they have no meaning outside it.
 */
public abstract class Account {
    protected final String accountNumber;
    protected BigDecimal balance;
    protected final LocalDate dateOpened;
    protected final String branch;
    private final String customerId;
    private String ownerName = "";

    /** Transactions recorded on this object (new ones, plus any history loaded for display). */
    private final List<Transaction> transactions = new ArrayList<>();
    private Transaction lastTransaction;

    protected Account(String accountNumber, String customerId, BigDecimal balance,
                      LocalDate dateOpened, String branch) {
        if (customerId == null || customerId.isBlank()) {
            throw new IllegalArgumentException("An account must be held by a customer.");
        }
        this.accountNumber = accountNumber;
        this.customerId = customerId;
        this.balance = Money.round(balance);
        this.dateOpened = dateOpened;
        this.branch = branch;
    }

    // ---- behaviour that differs per account type (polymorphism / overriding) ----

    public abstract AccountType getType();

    /** Returns null if the withdrawal is allowed, otherwise the reason it is refused. */
    public abstract String checkWithdrawal(BigDecimal amount);

    /** Withdraws if this account type allows it. Returns false (and changes nothing) if refused. */
    public abstract boolean withdraw(BigDecimal amount);

    // ---- behaviour shared by every account ----

    /** OVERLOADING (1 of 2): deposit with a default note. */
    public void deposit(BigDecimal amount) {
        deposit(amount, "Deposit");
    }

    /** OVERLOADING (2 of 2): deposit with a custom note. */
    public void deposit(BigDecimal amount, String note) {
        BigDecimal value = requirePositive(amount);
        balance = balance.add(value);
        record(TransactionType.DEPOSIT, value, note == null || note.isBlank() ? "Deposit" : note.trim());
    }

    /** Credits interest to the balance and records an INTEREST transaction. */
    public void creditInterest(BigDecimal amount) {
        BigDecimal value = requirePositive(amount);
        balance = balance.add(value);
        record(TransactionType.INTEREST, value, "Monthly interest");
    }

    /** Subtracts money and records it. Only subclasses call this, after their own rule check. */
    protected void debit(BigDecimal amount, String note) {
        BigDecimal value = requirePositive(amount);
        balance = balance.subtract(value);
        record(TransactionType.WITHDRAWAL, value, note);
    }

    protected static BigDecimal requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("The amount must be greater than zero.");
        }
        return Money.round(amount);
    }

    private void record(TransactionType type, BigDecimal amount, String note) {
        Transaction t = new Transaction(accountNumber, type, amount, balance, note);
        transactions.add(t);
        lastTransaction = t;
    }

    /** Funds the holder can use right now. Cheque accounts add their overdraft headroom. */
    public BigDecimal getAvailableFunds() {
        return balance;
    }

    public BigDecimal getBalance() { return balance; }
    public String getAccountNumber() { return accountNumber; }
    public LocalDate getDateOpened() { return dateOpened; }
    public String getBranch() { return branch; }
    public String getCustomerId() { return customerId; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName == null ? "" : ownerName; }
    public Transaction getLastTransaction() { return lastTransaction; }

    /** Read-only view: nobody can delete or reverse a transaction through the model. */
    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }

    /** Replaces the in-memory list with stored history (used when displaying history). */
    public void loadHistory(List<Transaction> history) {
        transactions.clear();
        transactions.addAll(history);
    }

    @Override
    public String toString() {
        return getType() + " " + accountNumber + " (" + Money.format(balance) + ")";
    }
}
