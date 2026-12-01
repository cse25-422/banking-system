package bank;

import static org.junit.jupiter.api.Assertions.*;

import bank.model.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Unit tests for the core model (no GUI, no database). */
class AccountModelTest {
    private static BigDecimal bd(String s) { return new BigDecimal(s); }

    private Account savings(String bal) {
        return new SavingsAccount("1", "C1", bd(bal), LocalDate.now(), "Main");
    }
    private Account investment(String bal) {
        return new InvestmentAccount("2", "C1", bd(bal), LocalDate.now(), "Main");
    }
    private Account cheque(String bal) {
        return new ChequeAccount("3", "C1", bd(bal), LocalDate.now(), "Main", "Acme", "Plot 1", bd("1000.00"));
    }

    @Test void depositUpdatesBalanceAndRecordsTransaction() {
        Account a = savings("100.00");
        a.deposit(bd("50.25"));
        assertEquals(bd("150.25"), a.getBalance());
        assertEquals(TransactionType.DEPOSIT, a.getLastTransaction().getType());
        assertEquals(bd("150.25"), a.getLastTransaction().getBalanceAfter());
    }

    @Test void overloadedDepositKeepsNote() {
        Account a = savings("0.00");
        a.deposit(bd("10.00"), "Gift");
        assertEquals("Gift", a.getLastTransaction().getNote());
    }

    @Test void depositRejectsZeroAndNegative() {
        assertThrows(IllegalArgumentException.class, () -> savings("1.00").deposit(bd("0")));
        assertThrows(IllegalArgumentException.class, () -> savings("1.00").deposit(bd("-5")));
    }

    @Test void savingsNeverAllowsWithdrawal() {
        Account a = savings("1000.00");
        assertFalse(a.withdraw(bd("1.00")));
        assertEquals(bd("1000.00"), a.getBalance());
        assertNotNull(a.checkWithdrawal(bd("1.00")));
    }

    @Test void investmentWithdrawsUpToBalance() {
        Account a = investment("600.00");
        assertTrue(a.withdraw(bd("600.00")));
        assertEquals(bd("0.00"), a.getBalance());
        assertFalse(a.withdraw(bd("0.01")));
    }

    @Test void chequeAllowsOverdraftUpToLimitOnly() {
        Account a = cheque("100.00");
        assertTrue(a.withdraw(bd("1100.00")));
        assertEquals(bd("-1000.00"), a.getBalance());
        assertFalse(a.withdraw(bd("0.01")));
    }

    @Test void chequeRequiresEmployer() {
        assertThrows(IllegalArgumentException.class, () ->
                new ChequeAccount("3", "C1", bd("0"), LocalDate.now(), "M", "", "", bd("1000")));
    }

    @Test void accountNeedsAHolder() {
        assertThrows(IllegalArgumentException.class, () ->
                new SavingsAccount("1", "", bd("0"), LocalDate.now(), "M"));
    }

    @Test void interestRatesAreCorrectToTwoDecimals() {
        assertEquals(bd("5.00"), ((InterestBearing) investment("100.00")).calculateInterest());
        assertEquals(bd("0.50"), ((InterestBearing) savings("1000.00")).calculateInterest());
        assertEquals(bd("0.01"), ((InterestBearing) savings("19.99")).calculateInterest()); // 0.009995 -> 0.01
        assertFalse(cheque("100.00") instanceof InterestBearing);
    }

    @Test void interestPaymentStateMachine() {
        InterestPayment p = new InterestPayment();
        Account inv = investment("1000.00");
        Transaction t = p.process(inv);
        assertNotNull(t);
        assertEquals(TransactionType.INTEREST, t.getType());
        assertEquals(bd("1050.00"), inv.getBalance());
        assertEquals(InterestPayment.State.IDLE, p.getState());
        assertNull(p.process(cheque("500.00")));
        assertEquals(InterestPayment.State.IDLE, p.getState());
    }

    @Test void investmentNeedsMinimumOpeningDeposit() {
        assertNotNull(AccountRequest.validate(AccountType.INVESTMENT, bd("499.99"), "", ""));
        assertNull(AccountRequest.validate(AccountType.INVESTMENT, bd("500.00"), "", ""));
        assertNotNull(AccountRequest.validate(AccountType.CHEQUE, bd("0"), "", ""));
        assertNull(AccountRequest.validate(AccountType.CHEQUE, bd("0"), "Acme", "Plot 1"));
    }

    @Test void requestCannotBeReviewedTwice() {
        AccountRequest r = new AccountRequest("C1", AccountType.SAVINGS, bd("0"), "", "");
        r.approve("S001");
        assertThrows(IllegalStateException.class, () -> r.reject("S001", "no"));
    }

    @Test void transactionListIsReadOnly() {
        Account a = savings("0.00");
        a.deposit(bd("1.00"));
        assertThrows(UnsupportedOperationException.class, () -> a.getTransactions().clear());
    }
}