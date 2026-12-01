package bank.model;

import bank.util.Money;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Creates the right Account subclass, so callers never need to know the concrete types. */
public final class AccountFactory {
    private AccountFactory() { }

    /** Opens a NEW account; any initial deposit is recorded as the first transaction. */
    public static Account open(AccountType type, String accountNumber, String customerId,
                               BigDecimal initialDeposit, String branch,
                               String employerName, String employerAddress) {
        String problem = AccountRequest.validate(type, initialDeposit, employerName, employerAddress);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        Account account = create(type, accountNumber, customerId, Money.ZERO, LocalDate.now(), branch,
                employerName, employerAddress, ChequeAccount.DEFAULT_OVERDRAFT_LIMIT);
        if (initialDeposit != null && initialDeposit.signum() > 0) {
            account.deposit(initialDeposit, "Initial deposit");
        }
        return account;
    }

    /** Re-creates an existing account from stored values (no transaction is recorded). */
    public static Account create(AccountType type, String accountNumber, String customerId,
                                 BigDecimal balance, LocalDate dateOpened, String branch,
                                 String employerName, String employerAddress, BigDecimal overdraftLimit) {
        return switch (type) {
            case SAVINGS -> new SavingsAccount(accountNumber, customerId, balance, dateOpened, branch);
            case INVESTMENT -> new InvestmentAccount(accountNumber, customerId, balance, dateOpened, branch);
            case CHEQUE -> new ChequeAccount(accountNumber, customerId, balance, dateOpened, branch,
                    employerName, employerAddress,
                    overdraftLimit == null ? ChequeAccount.DEFAULT_OVERDRAFT_LIMIT : overdraftLimit);
        };
    }
}
