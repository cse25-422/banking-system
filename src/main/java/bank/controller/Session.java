package bank.controller;

import bank.model.User;

/** Who is logged in right now. Shared by all controllers so access rules are enforced in one place. */
public class Session {
    private User currentUser;

    public void start(User user) {
        this.currentUser = user;
    }

    public void end() {
        if (currentUser != null) {
            currentUser.logout();
        }
        currentUser = null;
    }

    public User getCurrentUser() { return currentUser; }
    public boolean isLoggedIn() { return currentUser != null; }
}
