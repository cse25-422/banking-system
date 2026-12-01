package bank;

import bank.controller.AccountController;
import bank.controller.AuthController;
import bank.controller.Session;
import bank.controller.StaffController;
import bank.dao.AccountDAO;
import bank.dao.AccountRequestDAO;
import bank.dao.CustomerDAO;
import bank.dao.Database;
import bank.dao.StaffDAO;
import bank.dao.TransactionDAO;
import bank.dao.UserDAO;

/** Wires the layers together: Database -> DAOs -> Controllers. Views only ever receive controllers. */
public class AppContext {
    public final Database database;
    public final UserDAO userDAO;
    public final CustomerDAO customerDAO;
    public final StaffDAO staffDAO;
    public final AccountDAO accountDAO;
    public final TransactionDAO transactionDAO;
    public final AccountRequestDAO requestDAO;

    public final Session session = new Session();
    public final AuthController authController;
    public final AccountController accountController;
    public final StaffController staffController;

    public AppContext(Database database) {
        this.database = database;
        database.initSchema();
        userDAO = new UserDAO(database);
        customerDAO = new CustomerDAO(database, userDAO);
        staffDAO = new StaffDAO(database, userDAO);
        transactionDAO = new TransactionDAO(database);
        accountDAO = new AccountDAO(database, transactionDAO);
        requestDAO = new AccountRequestDAO(database);

        authController = new AuthController(session, userDAO, customerDAO, staffDAO, requestDAO);
        accountController = new AccountController(session, accountDAO, transactionDAO, requestDAO);
        staffController = new StaffController(session, database, accountDAO, transactionDAO, requestDAO);
    }
}
