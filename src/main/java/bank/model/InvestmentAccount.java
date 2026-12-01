package bank.model;

import bank.util.Money;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Investment: earns 5% per month, withdrawals up to the balance, opens with at least BWP 500. */
public class InvestmentAccount extends Account implements InterestBearing {
    public static final BigDecimal MONTHLY_RATE = new BigDecimal("0.05");
    public static final BigDecimal MIN_OPENING_BALANCE = new BigDecimal("500.00");

    public InvestmentAccount(String accountNumber, String customerId, BigDecimal balance,
                             LocalDate dateOpened, String branch) {
        super(accountNumber, customerId, balance, dateOpened, branch);
    }

    @Override
    public AccountType getType() {
        return AccountType.INVESTMENT;
    }

    @Override
    public String checkWithdrawal(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            return "The amount must be greater than zero.";
        }
        if (amount.compareTo(balance) > 0) {
            return "Insufficient funds. Available: " + Money.format(balance) + ".";
        }
        return null;
    }

    @Override
    public boolean withdraw(BigDecimal amount) {
        if (checkWithdrawal(amount) != null) {
            return false;
        }
        debit(amount, "Withdrawal");
        return true;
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