package bank.model;

import bank.util.Security;

public abstract class User {
    protected int userId;
    protected final String usernameHash;
    protected final String passwordHash;
    private boolean loggedIn;

    protected User(int userId, String usernameHash, String passwordHash) {
        this.userId = userId;
        this.usernameHash = usernameHash;
        this.passwordHash = passwordHash;
    }

    public abstract Role getRole();

    public abstract String getDisplayName();

    /** Checks the supplied credentials against the stored hashes. */
    public boolean login(String username, String password) {
        if (username == null || password == null) {
            return false;
        }
        boolean ok = Security.hashUsername(username).equals(usernameHash)
                && Security.verifyPassword(password, passwordHash);
        loggedIn = ok;
        return ok;
    }

    public void logout() {
        loggedIn = false;
    }

    public boolean isLoggedIn() { return loggedIn; }
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    public String getUsernameHash() { return usernameHash; }
    public String getPasswordHash() { return passwordHash; }
}