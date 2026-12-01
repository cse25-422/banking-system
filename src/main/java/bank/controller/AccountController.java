package bank.controller;

import bank.dao.AccountDAO;
import bank.dao.AccountRequestDAO;
import bank.dao.DataAccessException;
import bank.dao.TransactionDAO;
import bank.model.Account;
import bank.model.AccountRequest;
import bank.model.AccountType;
import bank.model.Customer;
import bank.model.Transaction;
import bank.model.TransactionType;
import bank.util.Money;
import java.math.BigDecimal;
import java.util.List;

/**
 * Customer-facing account operations: dashboard, deposit, withdraw, balance, history, requests.
 * Validates input, checks the customer owns the account, asks the model to apply the rules,
 * then asks the DAO to save the result.
 */
public class AccountController extends BaseController {
    private final AccountDAO accountDAO;
    private final TransactionDAO transactionDAO;
    private final AccountRequestDAO requestDAO;

    public AccountController(Session session, AccountDAO accountDAO, TransactionDAO transactionDAO,
                             AccountRequestDAO requestDAO) {
        super(session);
        this.accountDAO = accountDAO;
        this.transactionDAO = transactionDAO;
        this.requestDAO = requestDAO;
    }

    /** Customer dashboard: every account the logged-in customer holds. */
    public Result<List<Account>> getMyAccounts() {
        try {
            Customer customer = requireCustomer();
            List<Account> accounts = accountDAO.findByCustomer(customer.getCustomerId());
            customer.setAccounts(accounts);
            return Result.ok("OK", customer.viewDashboard());
        } catch (SecurityException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(dbProblem());
        }
    }

    public BigDecimal totalBalance(List<Account> accounts) {
        BigDecimal total = Money.ZERO;
        for (Account a : accounts) {
            total = total.add(a.getBalance());
        }
        return total;
    }

    public Result<Account> deposit(String accountNumber, String amountText, String note) {
        try {
            Customer customer = requireCustomer();
            BigDecimal amount = Money.parsePositive(amountText);
            Account account = ownedAccount(customer, accountNumber);
            account.deposit(amount, note);
            accountDAO.applyTransaction(account);
            return Result.ok("Deposited " + Money.format(amount) + ". New balance: "
                    + Money.format(account.getBalance()) + ".", account);
        } catch (IllegalArgumentException | SecurityException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(e.getMessage());
        }
    }

    public Result<Account> withdraw(String accountNumber, String amountText) {
        try {
            Customer customer = requireCustomer();
            BigDecimal amount = Money.parsePositive(amountText);
            Account account = ownedAccount(customer, accountNumber);
            String refusal = account.checkWithdrawal(amount);
            if (refusal != null || !account.withdraw(amount)) {
                return Result.fail(refusal != null ? refusal : "The withdrawal was refused.");
            }
            accountDAO.applyTransaction(account);
            return Result.ok("Withdrew " + Money.format(amount) + ". New balance: "
                    + Money.format(account.getBalance()) + ".", account);
        } catch (IllegalArgumentException | SecurityException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(e.getMessage());
        }
    }

    public Result<BigDecimal> getBalance(String accountNumber) {
        try {
            Customer customer = requireCustomer();
            return Result.ok("OK", customer.viewBalance(ownedAccount(customer, accountNumber)));
        } catch (SecurityException | IllegalArgumentException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(dbProblem());
        }
    }

    /** History of one of the customer's own accounts, newest first. A null filter means "all types". */
    public Result<List<Transaction>> getHistory(String accountNumber, TransactionType filter) {
        try {
            Customer customer = requireCustomer();
            Account account = ownedAccount(customer, accountNumber);
            account.loadHistory(transactionDAO.findByAccount(accountNumber));
            List<Transaction> history = customer.viewHistory(account).stream()
                    .filter(t -> filter == null || t.getType() == filter)
                    .toList();
            return Result.ok("OK", history);
        } catch (SecurityException | IllegalArgumentException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(dbProblem());
        }
    }

    /** A customer asks for another account; it waits for admin approval. */
    public Result<AccountRequest> requestAccount(String typeText, String depositText,
                                                 String employerName, String employerAddress) {
        try {
            Customer customer = requireCustomer();
            AccountType type = AuthController.parseType(typeText);
            if (type == null) {
                return Result.fail("Please choose an account type.");
            }
            BigDecimal deposit = Money.parseNonNegative(depositText);
            AccountRequest request = customer.requestAccount(type, deposit, employerName, employerAddress);
            requestDAO.insert(request);
            return Result.ok("Your " + type.getLabel() + " account request was sent for approval.", request);
        } catch (IllegalArgumentException | SecurityException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(dbProblem());
        }
    }

    public Result<List<AccountRequest>> getMyRequests() {
        try {
            Customer customer = requireCustomer();
            return Result.ok("OK", requestDAO.findByCustomer(customer.getCustomerId()));
        } catch (SecurityException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(dbProblem());
        }
    }

    private Account ownedAccount(Customer customer, String accountNumber) {
        Account account = accountDAO.findByNumber(accountNumber == null ? "" : accountNumber.trim())
                .orElseThrow(() -> new IllegalArgumentException("Account not found."));
        if (!customer.holds(account)) {
            throw new SecurityException("You can only access your own accounts.");
        }
        return account;
    }

    private static String dbProblem() {
        return "The system could not reach the database. Please try again.";
    }
}
