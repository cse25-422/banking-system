package bank.controller;

import bank.model.Admin;
import bank.model.Customer;
import bank.model.Staff;
import bank.model.User;

public abstract class BaseController {
    protected final Session session;

    protected BaseController(Session session) {
        this.session = session;
    }

    protected Customer requireCustomer() {
        User user = session.getCurrentUser();
        if (user instanceof Customer customer) {
            return customer;
        }
        throw new SecurityException("Only a logged-in customer can do this.");
    }

    protected Staff requireStaff() {
        User user = session.getCurrentUser();
        if (user instanceof Staff staff) {
            return staff;
        }
        throw new SecurityException("Only bank staff can do this.");
    }

    protected Admin requireAdmin() {
        User user = session.getCurrentUser();
        if (user instanceof Admin admin) {
            return admin;
        }
        throw new SecurityException("Only an administrator can do this.");
    }
}
