package bank.model;

/** Front-line staff: searches accounts and helps with enquiries. Nothing more. */
public class Teller extends Staff {

    public Teller(int userId, String usernameHash, String passwordHash, String staffId, String fullName) {
        super(userId, usernameHash, passwordHash, staffId, fullName);
    }

    @Override
    public Role getRole() {
        return Role.TELLER;
    }
}