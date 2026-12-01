package bank;

import bank.model.Account;
import bank.model.AccountFactory;
import bank.model.AccountRequest;
import bank.model.AccountType;
import bank.model.Admin;
import bank.model.Customer;
import bank.model.Teller;
import bank.util.Security;
import java.math.BigDecimal;

/**
 * Sample data for the demonstration (brief: "a sample of 10 records must be inserted").
 * Creates 1 admin, 1 teller, 10 customers (one is a company), their accounts, some history
 * and two pending account requests. Runs only when the database is empty.
 */
public final class SeedData {
    public static final String CUSTOMER_PASSWORD = "Pass@1234";
    public static final String ADMIN_USER = "admin";
    public static final String ADMIN_PASSWORD = "Admin@123";
    public static final String TELLER_USER = "teller";
    public static final String TELLER_PASSWORD = "Teller@123";

    private static final String BRANCH = "Gaborone Main Branch";

    private SeedData() { }

    public static boolean seedIfEmpty(AppContext ctx) {
        if (!ctx.customerDAO.findAll().isEmpty()) {
            return false;
        }
        createStaff(ctx);
        createCustomers(ctx);
        return true;
    }

    private static void createStaff(AppContext ctx) {
        ctx.staffDAO.insert(new Admin(0, Security.hashUsername(ADMIN_USER), Security.hashPassword(ADMIN_PASSWORD),
                ctx.staffDAO.nextStaffId(), "Kagiso Bank Admin"));
        ctx.staffDAO.insert(new Teller(0, Security.hashUsername(TELLER_USER), Security.hashPassword(TELLER_PASSWORD),
                ctx.staffDAO.nextStaffId(), "Boipelo Teller"));
    }

    private static void createCustomers(AppContext ctx) {
        // username, first, surname, address, phone, id number, company name, company address
        String[][] people = {
                {"tshepo.molefe", "Tshepo", "Molefe", "Plot 123 Extension 12, Gaborone", "71234501", "123456701", "", ""},
                {"neo.kgosi", "Neo", "Kgosi", "Plot 45 Tlokweng", "71234502", "123456702", "", ""},
                {"kabo.seretse", "Kabo", "Seretse", "Plot 7 Phakalane, Gaborone", "71234503", "123456703", "", ""},
                {"lesego.mokgosi", "Lesego", "Mokgosi", "Plot 88 Mogoditshane", "71234504", "123456704", "", ""},
                {"boitumelo.phiri", "Boitumelo", "Phiri", "Plot 19 Francistown", "71234505", "123456705", "", ""},
                {"thabo.modise", "Thabo", "Modise", "Plot 301 Block 8, Gaborone", "71234506", "123456706", "", ""},
                {"naledi.ramotswa", "Naledi", "Ramotswa", "Plot 56 Maun", "71234507", "123456707", "", ""},
                {"onkabetse.tau", "Onkabetse", "Tau", "Plot 12 Palapye", "71234508", "123456708", "", ""},
                {"mpho.sebele", "Mpho", "Sebele", "Plot 77 Lobatse", "71234509", "123456709", "", ""},
                {"kalahari.traders", "Kalahari", "Traders", "Plot 5 Broadhurst Industrial, Gaborone", "3901234",
                        "BW20150001", "Kalahari Traders (Pty) Ltd", "Plot 5 Broadhurst Industrial, Gaborone"},
        };

        Customer[] c = new Customer[people.length];
        for (int i = 0; i < people.length; i++) {
            String[] p = people[i];
            c[i] = new Customer(0, Security.hashUsername(p[0]), Security.hashPassword(CUSTOMER_PASSWORD),
                    ctx.customerDAO.nextCustomerId(), p[1], p[2], p[3], p[4], p[5], p[6], p[7]);
            ctx.customerDAO.insert(c[i]);
        }

        // Savings accounts
        Account s1 = open(ctx, AccountType.SAVINGS, c[0], "2500.00", null, null);
        Account s2 = open(ctx, AccountType.SAVINGS, c[1], "800.00", null, null);
        Account s3 = open(ctx, AccountType.SAVINGS, c[3], "15000.00", null, null);
        Account s4 = open(ctx, AccountType.SAVINGS, c[6], "4200.00", null, null);
        Account s5 = open(ctx, AccountType.SAVINGS, c[8], "300.00", null, null);

        // Investment accounts
        Account i1 = open(ctx, AccountType.INVESTMENT, c[0], "10000.00", null, null);
        Account i2 = open(ctx, AccountType.INVESTMENT, c[2], "5000.00", null, null);
        Account i3 = open(ctx, AccountType.INVESTMENT, c[4], "750.00", null, null);
        Account i4 = open(ctx, AccountType.INVESTMENT, c[9], "120000.00", null, null);

        // Cheque accounts (employer details required)
        Account q1 = open(ctx, AccountType.CHEQUE, c[0], "8500.00", "Debswana Diamond Company", "Jwaneng Mine, Jwaneng");
        Account q2 = open(ctx, AccountType.CHEQUE, c[1], "6200.00", "Botswana Power Corporation", "Plot 9 Macheng Road, Gaborone");
        Account q3 = open(ctx, AccountType.CHEQUE, c[5], "9800.00", "Sefalana Holdings", "Plot 1 Lobatse Road, Gaborone");
        Account q4 = open(ctx, AccountType.CHEQUE, c[7], "7300.00", "Ministry of Health", "Government Enclave, Gaborone");
        Account q5 = open(ctx, AccountType.CHEQUE, c[8], "5400.00", "Orange Botswana", "Plot 50 Fairgrounds, Gaborone");
        Account q6 = open(ctx, AccountType.CHEQUE, c[9], "30000.00", "Kalahari Traders (Pty) Ltd", "Plot 5 Broadhurst Industrial, Gaborone");

        // A little history so the transaction screens have something to show
        deposit(ctx, s1, "500.00", "Salary savings");
        deposit(ctx, s3, "2000.00", "Bonus");
        deposit(ctx, i1, "1500.00", "Top-up");
        withdraw(ctx, i1, "2000.00");
        withdraw(ctx, i2, "750.00");
        deposit(ctx, q1, "3000.00", "Salary");
        withdraw(ctx, q1, "1200.00");
        withdraw(ctx, q2, "6500.00");           // dips into the overdraft
        deposit(ctx, q3, "9800.00", "Salary");
        withdraw(ctx, q3, "450.00");
        deposit(ctx, q4, "7300.00", "Salary");
        deposit(ctx, q6, "12000.00", "Customer payment");
        withdraw(ctx, q6, "8000.00");
        deposit(ctx, s2, "200.00", "Gift");
        deposit(ctx, s4, "300.00", "Savings");
        deposit(ctx, i3, "250.00", "Top-up");
        deposit(ctx, i4, "20000.00", "Investment top-up");
        deposit(ctx, s5, "50.00", "Savings");
        deposit(ctx, q5, "5400.00", "Salary");

        // Two requests waiting for the admin to approve
        ctx.requestDAO.insert(c[2].requestAccount(AccountType.CHEQUE, new BigDecimal("1000.00"),
                "Choppies Enterprises", "Plot 26 Tsolamosese, Gaborone"));
        ctx.requestDAO.insert(c[4].requestAccount(AccountType.SAVINGS, new BigDecimal("250.00"), "", ""));
    }

    private static Account open(AppContext ctx, AccountType type, Customer owner, String deposit,
                                String employer, String employerAddress) {
        Account account = AccountFactory.open(type, ctx.accountDAO.nextAccountNumber(), owner.getCustomerId(),
                new BigDecimal(deposit), BRANCH, employer, employerAddress);
        ctx.accountDAO.insert(account);
        return account;
    }

    private static void deposit(AppContext ctx, Account account, String amount, String note) {
        account.deposit(new BigDecimal(amount), note);
        ctx.accountDAO.applyTransaction(account);
    }

    private static void withdraw(AppContext ctx, Account account, String amount) {
        if (!account.withdraw(new BigDecimal(amount))) {
            throw new IllegalStateException("Seed withdrawal refused for " + account);
        }
        ctx.accountDAO.applyTransaction(account);
    }
}