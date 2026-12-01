package bank.model;

import bank.util.Money;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Savings: earns 0.05% per month and does NOT allow withdrawals. */
public class SavingsAccount extends Account implements InterestBearing {
    public static final BigDecimal MONTHLY_RATE = new BigDecimal("0.0005");

    public SavingsAccount(String accountNumber, String customerId, BigDecimal balance,
                          LocalDate dateOpened, String branch) {
        super(accountNumber, customerId, balance, dateOpened, branch);
    }

    @Override
    public AccountType getType() {
        return AccountType.SAVINGS;
    }

    @Override
    public String checkWithdrawal(BigDecimal amount) {
        return "Withdrawals are not allowed from a Savings account.";
    }

    @Override
    public boolean withdraw(BigDecimal amount) {
        return false; // always refused
    }

    @Override
    public BigDecimal getMonthlyRate() {
        return MONTHLY_RATE;
    }

    @Override
    public BigDecimal calculateInterest() {
        return Money.round(balance.multiply(MONTHLY_RATE));
    }
}