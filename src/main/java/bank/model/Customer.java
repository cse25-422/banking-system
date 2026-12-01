package bank.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A person or company that holds one or more accounts (AGGREGATION: accounts are held by,
 * but not exclusively owned by, the customer object graph). Company details are optional
 * for individuals.
 */
public class Customer extends User {
    private final String customerId;
    private final String firstName;
    private final String surname;
    private final String address;
    private final String phone;
    private final String idNumber;
    private final String companyName;
    private final String companyAddress;
    private final List<Account> accounts = new ArrayList<>();

    public Customer(int userId, String usernameHash, String passwordHash, String customerId,
                    String firstName, String surname, String address, String phone,
                    String idNumber, String companyName, String companyAddress) {
        super(userId, usernameHash, passwordHash);
        this.customerId = customerId;
        this.firstName = firstName;
        this.surname = surname;
        this.address = address;
        this.phone = phone;
        this.idNumber = idNumber;
        this.companyName = companyName == null ? "" : companyName;
        this.companyAddress = companyAddress == null ? "" : companyAddress;
    }

    @Override
    public Role getRole() {
        return Role.CUSTOMER;
    }

    @Override
    public String getDisplayName() {
        return getFullName();
    }

    public String getFullName() {
        return firstName + " " + surname;
    }

    /** The accounts shown on the customer's dashboard. */
    public List<Account> viewDashboard() {
        return Collections.unmodifiableList(accounts);
    }

    public void setAccounts(List<Account> held) {
        accounts.clear();
        accounts.addAll(held);
    }

    public boolean holds(Account account) {
        return account != null && customerId.equals(account.getCustomerId());
    }

    /** A customer can only see the balance of an account they hold. */
    public BigDecimal viewBalance(Account account) {
        requireHolds(account);
        return account.getBalance();
    }

    /** A customer can only see the history of an account they hold. */
    public List<Transaction> viewHistory(Account account) {
        requireHolds(account);
        return account.getTransactions();
    }

    /** Creates a request (not an account) for admin approval. */
    public AccountRequest requestAccount(AccountType type, BigDecimal initialDeposit,
                                         String employerName, String employerAddress) {
        String problem = AccountRequest.validate(type, initialDeposit, employerName, employerAddress);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        AccountRequest request = new AccountRequest(customerId, type, initialDeposit, employerName, employerAddress);
        request.setCustomerName(getFullName());
        return request;
    }

    private void requireHolds(Account account) {
        if (!holds(account)) {
            throw new SecurityException("You can only access your own accounts.");
        }
    }

    public String getCustomerId() { return customerId; }
    public String getFirstName() { return firstName; }
    public String getSurname() { return surname; }
    public String getAddress() { return address; }
    public String getPhone() { return phone; }
    public String getIdNumber() { return idNumber; }
    public String getCompanyName() { return companyName; }
    public String getCompanyAddress() { return companyAddress; }
}
