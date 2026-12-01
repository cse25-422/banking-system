package bank.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

public final class Transaction {
    private final String transactionId;
    private final String accountNumber;
    private final TransactionType type;
    private final BigDecimal amount;
    private final BigDecimal balanceAfter;
    private final LocalDateTime timestamp;
    private final String note;

    /** Creates a brand-new transaction stamped with the current date and time. */
    public Transaction(String accountNumber, TransactionType type, BigDecimal amount,
                       BigDecimal balanceAfter, String note) {
        this(UUID.randomUUID().toString(), accountNumber, type, amount, balanceAfter,
                LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS), note);
    }

    /** Re-creates a stored transaction. */
    public Transaction(String transactionId, String accountNumber, TransactionType type,
                       BigDecimal amount, BigDecimal balanceAfter, LocalDateTime timestamp, String note) {
        this.transactionId = transactionId;
        this.accountNumber = accountNumber;
        this.type = type;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.timestamp = timestamp;
        this.note = note == null ? "" : note;
    }

    public String getTransactionId() { return transactionId; }
    public String getAccountNumber() { return accountNumber; }
    public TransactionType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public LocalDate getDate() { return timestamp.toLocalDate(); }
    public LocalTime getTime() { return timestamp.toLocalTime(); }
    public String getNote() { return note; }
}