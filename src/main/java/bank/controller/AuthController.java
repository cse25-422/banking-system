package bank.controller;

import bank.dao.AccountRequestDAO;
import bank.dao.CustomerDAO;
import bank.dao.DataAccessException;
import bank.dao.StaffDAO;
import bank.dao.UserDAO;
import bank.dao.UserDAO.UserRow;
import bank.model.AccountRequest;
import bank.model.AccountType;
import bank.model.Customer;
import bank.model.Role;
import bank.model.User;
import bank.util.Money;
import bank.util.Security;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Login, logout and customer registration. Mediates between LoginView/RegistrationView and the model. */
public class AuthController extends BaseController {
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCK_MILLIS = 60_000;

    private final UserDAO userDAO;
    private final CustomerDAO customerDAO;
    private final StaffDAO staffDAO;
    private final AccountRequestDAO requestDAO;

    private final Map<String, Integer> failedAttempts = new HashMap<>();
    private final Map<String, Long> lockedUntil = new HashMap<>();

    public AuthController(Session session, UserDAO userDAO, CustomerDAO customerDAO,
                          StaffDAO staffDAO, AccountRequestDAO requestDAO) {
        super(session);
        this.userDAO = userDAO;
        this.customerDAO = customerDAO;
        this.staffDAO = staffDAO;
        this.requestDAO = requestDAO;
    }

    public Result<User> login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            return Result.fail("Enter your username and password.");
        }
        String hash = Security.hashUsername(username);
        long now = System.currentTimeMillis();
        if (lockedUntil.getOrDefault(hash, 0L) > now) {
            return Result.fail("Too many failed attempts. Please wait a minute and try again.");
        }
        try {
            Optional<UserRow> row = userDAO.findByUsernameHash(hash);
            User user = row.flatMap(this::loadUser).orElse(null);
            if (user == null || !user.login(username, password)) {
                int attempts = failedAttempts.merge(hash, 1, Integer::sum);
                if (attempts >= MAX_FAILED_ATTEMPTS) {
                    lockedUntil.put(hash, now + LOCK_MILLIS);
                    failedAttempts.remove(hash);
                }
                return Result.fail("Invalid username or password.");
            }
            failedAttempts.remove(hash);
            session.start(user);
            return Result.ok("Welcome, " + user.getDisplayName() + ".", user);
        } catch (DataAccessException e) {
            return Result.fail("The system could not reach the database. Please try again.");
        }
    }

    private Optional<User> loadUser(UserRow row) {
        if (Role.valueOf(row.role()) == Role.CUSTOMER) {
            return customerDAO.findByUserId(row.userId()).map(c -> (User) c);
        }
        return staffDAO.findByUserId(row.userId()).map(s -> (User) s);
    }

    public void logout() {
        session.end();
    }

    public boolean isLoggedIn() {
        return session.isLoggedIn();
    }

    public User getCurrentUser() {
        return session.getCurrentUser();
    }

    /** Registers a new customer and, optionally, files a first account request for admin approval. */
    public Result<Customer> register(RegistrationForm f) {
        String firstName = clean(f.firstName());
        String surname = clean(f.surname());
        String address = clean(f.address());
        String phone = clean(f.phone());
        String idNumber = clean(f.idNumber());
        String username = clean(f.username());

        if (firstName.isEmpty() || surname.isEmpty() || address.isEmpty()
                || phone.isEmpty() || idNumber.isEmpty()) {
            return Result.fail("First name, surname, address, phone number and ID number are required.");
        }
        if (!phone.matches("[+0-9 ]{7,15}")) {
            return Result.fail("Enter a valid phone number (7-15 digits).");
        }
        if (!idNumber.matches("[A-Za-z0-9]{6,20}")) {
            return Result.fail("Enter a valid ID number (6-20 letters or digits).");
        }
        if (username.length() < 4) {
            return Result.fail("The username must be at least 4 characters.");
        }
        if (f.password() == null || f.password().length() < 6) {
            return Result.fail("The password must be at least 6 characters.");
        }
        if (!f.password().equals(f.confirmPassword())) {
            return Result.fail("The passwords do not match.");
        }

        AccountType type = parseType(f.accountType());
        BigDecimal deposit = Money.ZERO;
        if (type != null) {
            try {
                deposit = Money.parseNonNegative(f.initialDeposit());
            } catch (IllegalArgumentException e) {
                return Result.fail(e.getMessage());
            }
            String problem = AccountRequest.validate(type, deposit, f.employerName(), f.employerAddress());
            if (problem != null) {
                return Result.fail(problem);
            }
        }

        try {
            String usernameHash = Security.hashUsername(username);
            if (userDAO.usernameExists(usernameHash)) {
                return Result.fail("That username is already taken.");
            }
            if (customerDAO.idNumberExists(idNumber)) {
                return Result.fail("A customer with that ID number is already registered.");
            }
            Customer customer = new Customer(0, usernameHash, Security.hashPassword(f.password()),
                    customerDAO.nextCustomerId(), firstName, surname, address, phone, idNumber,
                    clean(f.companyName()), clean(f.companyAddress()));
            customerDAO.insert(customer);

            String message = "Registration successful.";
            if (type != null) {
                AccountRequest request = customer.requestAccount(type, deposit, f.employerName(), f.employerAddress());
                requestDAO.insert(request);
                message += " Your " + type.getLabel() + " account request is waiting for approval.";
            }
            return Result.ok(message + " You can now log in.", customer);
        } catch (DataAccessException e) {
            return Result.fail("Registration failed because of a database problem. Please try again.");
        }
    }

    static AccountType parseType(String text) {
        if (text == null || text.isBlank() || text.equalsIgnoreCase("None")) {
            return null;
        }
        for (AccountType t : AccountType.values()) {
            if (t.name().equalsIgnoreCase(text.trim()) || t.getLabel().equalsIgnoreCase(text.trim())) {
                return t;
            }
        }
        return null;
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }
}
