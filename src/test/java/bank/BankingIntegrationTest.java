package bank;

import static org.junit.jupiter.api.Assertions.*;

import bank.controller.*;
import bank.model.*;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import bank.dao.Database;

/**
 * Integration tests: controller (what each view calls) -> model rules -> JDBC DAOs -> H2 database.
 * Each test gets a fresh in-memory database with the sample data loaded.
 */
class BankingIntegrationTest {
    private AppContext ctx;

    @BeforeEach
    void setUp() {
        ctx = new AppContext(Database.inMemory("test" + UUID.randomUUID().toString().replace("-", "")));
        assertTrue(SeedData.seedIfEmpty(ctx));
    }

    private static BigDecimal bd(String s) { return new BigDecimal(s); }

    private void login(String user, String pass) {
        ctx.authController.logout();
        Result<User> r = ctx.authController.login(user, pass);
        assertTrue(r.isSuccess(), r.getMessage());
    }

    private Account myAccount(AccountType type) {
        return ctx.accountController.getMyAccounts().getData().stream()
                .filter(a -> a.getType() == type).findFirst().orElseThrow();
    }

    @Test void seedDataHasTenCustomersAndTwoStaff() {
        assertEquals(10, ctx.customerDAO.findAll().size());
        assertEquals(2, ctx.requestDAO.findPending().size());
        login(SeedData.ADMIN_USER, SeedData.ADMIN_PASSWORD);
        login(SeedData.TELLER_USER, SeedData.TELLER_PASSWORD);
    }

    @Test void loginSuccessAndFailure() {
        assertFalse(ctx.authController.login("tshepo.molefe", "wrong").isSuccess());
        assertFalse(ctx.authController.login("nobody", "Pass@1234").isSuccess());
        assertFalse(ctx.authController.login("", "").isSuccess());
        Result<User> ok = ctx.authController.login("tshepo.molefe", SeedData.CUSTOMER_PASSWORD);
        assertTrue(ok.isSuccess());
        assertEquals(Role.CUSTOMER, ok.getData().getRole());
        ctx.authController.logout();
        assertFalse(ctx.authController.isLoggedIn());
    }

    @Test void accountLockedAfterFiveFailedAttempts() {
        for (int i = 0; i < 5; i++) ctx.authController.login("neo.kgosi", "bad");
        assertFalse(ctx.authController.login("neo.kgosi", SeedData.CUSTOMER_PASSWORD).isSuccess());
    }

    @Test void credentialsAreNotStoredInReadableForm() {
        Customer c = ctx.customerDAO.findAll().get(0);
        assertNotEquals("tshepo.molefe", c.getUsernameHash());
        assertFalse(c.getPasswordHash().contains(SeedData.CUSTOMER_PASSWORD));
    }

    @Test void fullFlowLoginDepositPersistsToDatabase() {
        login("tshepo.molefe", SeedData.CUSTOMER_PASSWORD);
        Account before = myAccount(AccountType.SAVINGS);
        BigDecimal start = before.getBalance();
        Result<Account> r = ctx.accountController.deposit(before.getAccountNumber(), "1,000.50", "Test deposit");
        assertTrue(r.isSuccess(), r.getMessage());

        Account stored = ctx.accountDAO.findByNumber(before.getAccountNumber()).orElseThrow();
        assertEquals(start.add(bd("1000.50")), stored.getBalance());
        List<Transaction> history = ctx.transactionDAO.findByAccount(before.getAccountNumber());
        assertEquals("Test deposit", history.get(0).getNote());
        assertEquals(TransactionType.DEPOSIT, history.get(0).getType());
        assertEquals(stored.getBalance(), history.get(0).getBalanceAfter());
    }

    @Test void depositValidation() {
        login("tshepo.molefe", SeedData.CUSTOMER_PASSWORD);
        String acc = myAccount(AccountType.SAVINGS).getAccountNumber();
        assertFalse(ctx.accountController.deposit(acc, "abc", "").isSuccess());
        assertFalse(ctx.accountController.deposit(acc, "-5", "").isSuccess());
        assertFalse(ctx.accountController.deposit(acc, "0", "").isSuccess());
        assertFalse(ctx.accountController.deposit(acc, "10.123", "").isSuccess());
        assertFalse(ctx.accountController.deposit(acc, "", "").isSuccess());
    }

    @Test void withdrawalRulesPerAccountType() {
        login("tshepo.molefe", SeedData.CUSTOMER_PASSWORD);
        Account sav = myAccount(AccountType.SAVINGS);
        Account inv = myAccount(AccountType.INVESTMENT);
        Account chq = myAccount(AccountType.CHEQUE);

        assertFalse(ctx.accountController.withdraw(sav.getAccountNumber(), "1").isSuccess());
        assertFalse(ctx.accountController.withdraw(inv.getAccountNumber(), "99999999").isSuccess());
        assertTrue(ctx.accountController.withdraw(inv.getAccountNumber(), "100").isSuccess());
        BigDecimal chqBalance = chq.getBalance();
        assertTrue(ctx.accountController.withdraw(chq.getAccountNumber(), chqBalance.add(bd("500")).toPlainString()).isSuccess());
        assertEquals(bd("-500.00"), ctx.accountDAO.findByNumber(chq.getAccountNumber()).orElseThrow().getBalance());
        assertFalse(ctx.accountController.withdraw(chq.getAccountNumber(), "600").isSuccess()); // beyond overdraft
    }

    @Test void customerCannotTouchAnotherCustomersAccount() {
        login("neo.kgosi", SeedData.CUSTOMER_PASSWORD);
        String tshepoAcc = ctx.accountDAO.findByCustomer(
                ctx.customerDAO.findAll().get(0).getCustomerId()).get(0).getAccountNumber();
        assertFalse(ctx.accountController.deposit(tshepoAcc, "10", "").isSuccess());
        assertFalse(ctx.accountController.withdraw(tshepoAcc, "10").isSuccess());
        assertFalse(ctx.accountController.getHistory(tshepoAcc, null).isSuccess());
        assertFalse(ctx.accountController.getBalance(tshepoAcc).isSuccess());
    }

    @Test void roleBasedAccessControl() {
        login("tshepo.molefe", SeedData.CUSTOMER_PASSWORD);
        assertFalse(ctx.staffController.searchAccounts("Molefe").isSuccess());
        assertFalse(ctx.staffController.payInterest().isSuccess());

        login(SeedData.TELLER_USER, SeedData.TELLER_PASSWORD);
        assertTrue(ctx.staffController.searchAccounts("Molefe").isSuccess());
        assertFalse(ctx.staffController.getPendingRequests().isSuccess());
        assertFalse(ctx.staffController.approveRequest(1).isSuccess());
        assertFalse(ctx.staffController.payInterest().isSuccess());
        assertFalse(ctx.accountController.deposit("1000000001", "10", "").isSuccess());
    }

    @Test void staffSearchByIdAccountNumberAndName() {
        login(SeedData.TELLER_USER, SeedData.TELLER_PASSWORD);
        assertEquals(3, ctx.staffController.searchAccounts("123456701").getData().size()); // Tshepo: 3 accounts
        String acc = ctx.staffController.searchAccounts("molefe").getData().get(0).getAccountNumber();
        assertEquals(1, ctx.staffController.searchAccounts(acc).getData().size());
        assertTrue(ctx.staffController.searchAccounts("zzzz").getData().isEmpty());
        assertFalse(ctx.staffController.searchAccounts("  ").isSuccess());
        assertTrue(ctx.staffController.getHistory(acc, null).isSuccess());
    }

    @Test void registrationThenApprovalOpensAccountWithInitialDeposit() {
        RegistrationForm form = new RegistrationForm("Test", "User", "Plot 1", "71111111", "ID9999999", "", "",
                "test.user", "secret1", "secret1", "Investment", "750.00", "", "");
        Result<Customer> reg = ctx.authController.register(form);
        assertTrue(reg.isSuccess(), reg.getMessage());

        login("test.user", "secret1");
        assertTrue(ctx.accountController.getMyAccounts().getData().isEmpty()); // nothing until approved
        assertEquals(RequestStatus.PENDING, ctx.accountController.getMyRequests().getData().get(0).getStatus());

        login(SeedData.ADMIN_USER, SeedData.ADMIN_PASSWORD);
        AccountRequest req = ctx.staffController.getPendingRequests().getData().stream()
                .filter(r -> r.getCustomerName().equals("Test User")).findFirst().orElseThrow();
        Result<Account> approved = ctx.staffController.approveRequest(req.getRequestId());
        assertTrue(approved.isSuccess(), approved.getMessage());
        assertFalse(ctx.staffController.approveRequest(req.getRequestId()).isSuccess()); // no double approval

        login("test.user", "secret1");
        Account opened = myAccount(AccountType.INVESTMENT);
        assertEquals(bd("750.00"), opened.getBalance());
        assertEquals(1, ctx.transactionDAO.findByAccount(opened.getAccountNumber()).size());
    }

    @Test void rejectedRequestKeepsReasonForCustomer() {
        login("kabo.seretse", SeedData.CUSTOMER_PASSWORD);
        login(SeedData.ADMIN_USER, SeedData.ADMIN_PASSWORD);
        AccountRequest req = ctx.staffController.getPendingRequests().getData().get(0);
        assertFalse(ctx.staffController.rejectRequest(req.getRequestId(), " ").isSuccess());
        assertTrue(ctx.staffController.rejectRequest(req.getRequestId(), "Missing payslip").isSuccess());
        AccountRequest stored = ctx.requestDAO.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.REJECTED, stored.getStatus());
        assertEquals("Missing payslip", stored.getReason());
    }

    @Test void registrationValidation() {
        RegistrationForm base = new RegistrationForm("A", "B", "Addr", "71111111", "ID1234567", "", "",
                "newuser1", "secret1", "secret1", "None", "", "", "");
        assertFalse(ctx.authController.register(new RegistrationForm("", "B", "Addr", "71111111", "ID1234567", "", "",
                "newuser1", "secret1", "secret1", "None", "", "", "")).isSuccess());
        assertFalse(ctx.authController.register(new RegistrationForm("A", "B", "Addr", "71111111", "ID1234567", "", "",
                "newuser1", "secret1", "different", "None", "", "", "")).isSuccess());
        assertFalse(ctx.authController.register(new RegistrationForm("A", "B", "Addr", "71111111", "ID1234567", "", "",
                "tshepo.molefe", "secret1", "secret1", "None", "", "", "")).isSuccess());   // username taken
        assertFalse(ctx.authController.register(new RegistrationForm("A", "B", "Addr", "71111111", "123456701", "", "",
                "newuser1", "secret1", "secret1", "None", "", "", "")).isSuccess());        // ID taken
        assertFalse(ctx.authController.register(new RegistrationForm("A", "B", "Addr", "71111111", "ID1234567", "", "",
                "newuser1", "secret1", "secret1", "Cheque", "0", "", "")).isSuccess());     // no employer
        assertFalse(ctx.authController.register(new RegistrationForm("A", "B", "Addr", "71111111", "ID1234567", "", "",
                "newuser1", "secret1", "secret1", "Investment", "100", "", "")).isSuccess()); // < 500
        assertTrue(ctx.authController.register(base).isSuccess());
    }

    @Test void monthlyInterestIsPaidOnceAndOnlyToInterestBearingAccounts() {
        login(SeedData.ADMIN_USER, SeedData.ADMIN_PASSWORD);
        long bearing = ctx.accountDAO.findAll().stream().filter(a -> a instanceof InterestBearing).count();
        BigDecimal chequeTotalBefore = ctx.accountDAO.findAll().stream()
                .filter(a -> a instanceof ChequeAccount).map(Account::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        Account inv = ctx.accountDAO.findAll().stream().filter(a -> a instanceof InvestmentAccount).findFirst().orElseThrow();
        BigDecimal expected = inv.getBalance().add(inv.getBalance().multiply(bd("0.05")).setScale(2, java.math.RoundingMode.HALF_UP));

        YearMonth month = YearMonth.of(2026, 10);
        Result<InterestRunResult> run = ctx.staffController.payInterest(month);
        assertTrue(run.isSuccess(), run.getMessage());
        assertEquals(bearing, run.getData().credited().size());
        assertEquals(expected, ctx.accountDAO.findByNumber(inv.getAccountNumber()).orElseThrow().getBalance());
        assertEquals(TransactionType.INTEREST, ctx.transactionDAO.findByAccount(inv.getAccountNumber()).get(0).getType());
        BigDecimal chequeTotalAfter = ctx.accountDAO.findAll().stream()
                .filter(a -> a instanceof ChequeAccount).map(Account::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(chequeTotalBefore, chequeTotalAfter);

        Result<InterestRunResult> again = ctx.staffController.payInterest(month);   // same month
        assertTrue(again.isSuccess());
        assertEquals(0, again.getData().credited().size());
        assertEquals(expected, ctx.accountDAO.findByNumber(inv.getAccountNumber()).orElseThrow().getBalance());
        assertEquals(bearing, ctx.staffController.payInterest(YearMonth.of(2026, 11)).getData().credited().size());
    }

    @Test void transactionHistoryIsNewestFirstAndFilterable() {
        login("tshepo.molefe", SeedData.CUSTOMER_PASSWORD);
        Account inv = myAccount(AccountType.INVESTMENT);
        ctx.accountController.deposit(inv.getAccountNumber(), "10", "latest");
        List<Transaction> all = ctx.accountController.getHistory(inv.getAccountNumber(), null).getData();
        assertEquals("latest", all.get(0).getNote());
        List<Transaction> withdrawals = ctx.accountController.getHistory(inv.getAccountNumber(), TransactionType.WITHDRAWAL).getData();
        assertFalse(withdrawals.isEmpty());
        assertTrue(withdrawals.stream().allMatch(t -> t.getType() == TransactionType.WITHDRAWAL));
    }

    @Test void failedTransactionRollsBackBalanceAndHistoryTogether() {
        login("tshepo.molefe", SeedData.CUSTOMER_PASSWORD);
        Account sav = myAccount(AccountType.SAVINGS);
        int txBefore = ctx.transactionDAO.countAll();
        // stale object: someone else changes the balance first -> optimistic check must reject
        Account stale = ctx.accountDAO.findByNumber(sav.getAccountNumber()).orElseThrow();
        ctx.accountController.deposit(sav.getAccountNumber(), "5", "first");
        stale.deposit(bd("7"));
        assertThrows(bank.dao.DataAccessException.class, () -> ctx.accountDAO.applyTransaction(stale));
        assertEquals(txBefore + 1, ctx.transactionDAO.countAll());
    }
}