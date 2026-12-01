package bank.model;

import bank.util.Money;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Cheque: used for salaries, so the holder must be employed (employer name and address).
 * Allows any deposit/withdrawal, with an overdraft up to an agreed limit. Pays no interest,
 * so it deliberately does NOT implement InterestBearing.
 */
public class ChequeAccount extends Account {
    public static final BigDecimal DEFAULT_OVERDRAFT_LIMIT = new BigDecimal("1000.00");

    private final String employerName;
    private final String employerAddress;
    private final BigDecimal overdraftLimit;

    public ChequeAccount(String accountNumber, String customerId, BigDecimal balance,
                         LocalDate dateOpened, String branch,
                         String employerName, String employerAddress, BigDecimal overdraftLimit) {
        super(accountNumber, customerId, balance, dateOpened, branch);
        if (employerName == null || employerName.isBlank()
                || employerAddress == null || employerAddress.isBlank()) {
            throw new IllegalArgumentException("A cheque account needs the employer's name and address.");
        }
        this.employerName = employerName.trim();
        this.employerAddress = employerAddress.trim();
        this.overdraftLimit = Money.round(overdraftLimit);
    }

    @Override
    public AccountType getType() {
        return AccountType.CHEQUE;
    }

    @Override
    public BigDecimal getAvailableFunds() {
        return balance.add(overdraftLimit);
    }

    @Override
    public String checkWithdrawal(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            return "The amount must be greater than zero.";
        }
        if (amount.compareTo(getAvailableFunds()) > 0) {
            return "Exceeds your balance plus overdraft limit. Available: "
                    + Money.format(getAvailableFunds()) + ".";
        }
        return null;
    }

    @Override
    public boolean withdraw(BigDecimal amount) {
        if (checkWithdrawal(amount) != null) {
            return false;
        }
        boolean usesOverdraft = amount.compareTo(balance) > 0;
        debit(amount, usesOverdraft ? "Withdrawal (overdraft used)" : "Withdrawal");
        return true;
    }

    public String getEmployerName() { return employerName; }
    public String getEmployerAddress() { return employerAddress; }
    public BigDecimal getOverdraftLimit() { return overdraftLimit; }
}
