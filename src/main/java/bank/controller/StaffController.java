package bank.controller;

import bank.dao.AccountDAO;
import bank.dao.AccountRequestDAO;
import bank.dao.Database;
import bank.dao.DataAccessException;
import bank.dao.TransactionDAO;
import bank.model.Account;
import bank.model.AccountRequest;
import bank.model.Admin;
import bank.model.InterestBearing;
import bank.model.InterestRunResult;
import bank.model.RequestStatus;
import bank.model.Role;
import bank.model.Staff;
import bank.model.Transaction;
import bank.model.TransactionType;
import bank.util.Money;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

/** Operations for tellers and admins: search, view history, approve requests, pay interest. */
public class StaffController extends BaseController {
    public static final String DEFAULT_BRANCH = "Gaborone Main Branch";

    private final Database db;
    private final AccountDAO accountDAO;
    private final TransactionDAO transactionDAO;
    private final AccountRequestDAO requestDAO;

    public StaffController(Session session, Database db, AccountDAO accountDAO,
                           TransactionDAO transactionDAO, AccountRequestDAO requestDAO) {
        super(session);
        this.db = db;
        this.accountDAO = accountDAO;
        this.transactionDAO = transactionDAO;
        this.requestDAO = requestDAO;
    }

    /** Lets the view decide which tabs to show without knowing about model classes. */
    public boolean isAdmin() {
        return session.isLoggedIn() && session.getCurrentUser().getRole() == Role.ADMIN;
    }

    public boolean isStaff() {
        return session.isLoggedIn() && session.getCurrentUser().getRole() != Role.CUSTOMER;
    }

    // ---- teller + admin ----

    public Result<List<Account>> searchAccounts(String query) {
        try {
            Staff staff = requireStaff();
            if (query == null || query.isBlank()) {
                return Result.fail("Enter an ID number, an account number or a customer name.");
            }
            List<Account> found = staff.searchAccount(query, accountDAO);
            return Result.ok(found.size() + " account(s) found.", found);
        } catch (SecurityException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(dbProblem());
        }
    }

    /** Read-only history of any account. There is deliberately no way to change or reverse one. */
    public Result<List<Transaction>> getHistory(String accountNumber, TransactionType filter) {
        try {
            Staff staff = requireStaff();
            Account account = accountDAO.findByNumber(accountNumber == null ? "" : accountNumber.trim())
                    .orElseThrow(() -> new IllegalArgumentException("Account not found."));
            account.loadHistory(transactionDAO.findByAccount(account.getAccountNumber()));
            List<Transaction> history = staff.viewTransactionHistory(account).stream()
                    .filter(t -> filter == null || t.getType() == filter)
                    .toList();
            return Result.ok("OK", history);
        } catch (SecurityException | IllegalArgumentException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(dbProblem());
        }
    }

    // ---- admin only ----

    public Result<List<AccountRequest>> getPendingRequests() {
        try {
            requireAdmin();
            return Result.ok("OK", requestDAO.findPending());
        } catch (SecurityException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(dbProblem());
        }
    }

    /** Approves a request: opens the account and marks the request approved in ONE transaction. */
    public Result<Account> approveRequest(int requestId) {
        try {
            Admin admin = requireAdmin();
            AccountRequest request = requestDAO.findById(requestId)
                    .orElseThrow(() -> new IllegalArgumentException("Request not found."));
            if (request.getStatus() != RequestStatus.PENDING) {
                return Result.fail("This request has already been " + request.getStatus().name().toLowerCase() + ".");
            }
            Account account = admin.approveAccount(request, accountDAO.nextAccountNumber(), DEFAULT_BRANCH);
            db.transaction(c -> {
                accountDAO.insert(c, account);
                requestDAO.updateReview(c, request);
                return null;
            });
            return Result.ok("Approved. " + request.getAccountType().getLabel() + " account "
                    + account.getAccountNumber() + " opened for " + request.getCustomerName() + ".", account);
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(e.getMessage());
        }
    }

    public Result<AccountRequest> rejectRequest(int requestId, String reason) {
        try {
            Admin admin = requireAdmin();
            if (reason == null || reason.isBlank()) {
                return Result.fail("Please give a reason so the customer knows why.");
            }
            AccountRequest request = requestDAO.findById(requestId)
                    .orElseThrow(() -> new IllegalArgumentException("Request not found."));
            admin.rejectAccount(request, reason);
            db.transaction(c -> {
                requestDAO.updateReview(c, request);
                return null;
            });
            return Result.ok("Request rejected.", request);
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail(e.getMessage());
        }
    }

    /** Monthly interest run for the current month. */
    public Result<InterestRunResult> payInterest() {
        return payInterest(YearMonth.now());
    }

    /**
     * Pays interest for the given month to every interest-bearing account that has not
     * already been paid for it. All payments are saved together or not at all.
     */
    public Result<InterestRunResult> payInterest(YearMonth period) {
        try {
            Admin admin = requireAdmin();
            Set<String> alreadyPaid = accountDAO.findPaidAccounts(period);
            List<Account> due = accountDAO.findAll().stream()
                    .filter(a -> !alreadyPaid.contains(a.getAccountNumber()))
                    .toList();
            long alreadyCount = accountDAO.findAll().stream()
                    .filter(a -> a instanceof InterestBearing && alreadyPaid.contains(a.getAccountNumber()))
                    .count();

            InterestRunResult result = admin.payInterest(due);
            db.transaction(c -> {
                for (Account account : result.credited()) {
                    accountDAO.applyTransaction(c, account, account.getLastTransaction());
                    accountDAO.logInterest(c, account.getAccountNumber(), period);
                }
                return null;
            });
            String message = "Interest for " + period + ": " + result.credited().size() + " account(s) paid, "
                    + Money.format(Money.round(result.totalPaid())) + " in total";
            if (alreadyCount > 0) {
                message += "; " + alreadyCount + " already paid this month";
            }
            return Result.ok(message + ".", result);
        } catch (SecurityException e) {
            return Result.fail(e.getMessage());
        } catch (DataAccessException e) {
            return Result.fail("Interest run failed and nothing was changed: " + e.getMessage());
        }
    }

    private static String dbProblem() {
        return "The system could not reach the database. Please try again.";
    }
}
