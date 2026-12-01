package bank.controller;

/**
 * Raw text typed on the registration screen. The view just fills it in;
 * the AuthController validates and converts it.
 */
public record RegistrationForm(
        String firstName, String surname, String address, String phone, String idNumber,
        String companyName, String companyAddress,
        String username, String password, String confirmPassword,
        String accountType,            // "", "Savings", "Investment" or "Cheque"
        String initialDeposit,
        String employerName, String employerAddress) { }
