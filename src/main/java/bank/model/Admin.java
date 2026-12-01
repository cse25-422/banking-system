package bank.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Staff who approve account requests and trigger the monthly interest payment. */
public class Admin extends Staff {

    public Admin(int userId, String usernameHash, String passwordHash, String staffId, String fullName) {
        super(userId, usernameHash, passwordHash, staffId, fullName);
    }

    @Override
    public Role getRole() {
        return Role.ADMIN;
    }

    /** Approves a pending request and returns the newly opened account (with its first deposit). */
    public Account approveAccount(AccountRequest request, String accountNumber, String branch) {
        request.approve(staffId);
        return AccountFactory.open(request.getAccountType(), accountNumber, request.getCustomerId(),
                request.getInitialDeposit(), branch, request.getEmployerName(), request.getEmployerAddress());
    }

    public void rejectAccount(AccountRequest request, String reason) {
        request.reject(staffId, reason);
    }

    public InterestRunResult payInterest(Collection<Account> accounts) {
        List<Account> credited = new ArrayList<>();
        int skipped = 0;
        BigDecimal total = BigDecimal.ZERO;
        for (Account account : accounts) {
            InterestPayment payment = new InterestPayment();
            Transaction t = payment.process(account);
            if (t == null) {
                skipped++;
            } else {
                credited.add(account);
                total = total.add(t.getAmount());
            }
        }
        return new InterestRunResult(credited, skipped, total);
    }
}