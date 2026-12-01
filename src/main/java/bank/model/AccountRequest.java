package bank.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * A customer's application to open an account. It stays PENDING until an admin approves or
 * rejects it; only an approved request becomes a real Account. Keeping the request on file
 * means a rejected customer does not have to start from scratch (interview: "resubmission problem").
 */
public class AccountRequest {
    private int requestId;
    private final String customerId;
    private String customerName = "";
    private final AccountType accountType;
    private final BigDecimal initialDeposit;
    private final String employerName;
    private final String employerAddress;
    private RequestStatus status = RequestStatus.PENDING;
    private final LocalDateTime requestedAt;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private String reason = "";

    public AccountRequest(String customerId, AccountType accountType, BigDecimal initialDeposit,
                          String employerName, String employerAddress) {
        this(0, customerId, accountType, initialDeposit, employerName, employerAddress,
                RequestStatus.PENDING, LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS), null, null, "");
    }

    public AccountRequest(int requestId, String customerId, AccountType accountType, BigDecimal initialDeposit,
                          String employerName, String employerAddress, RequestStatus status,
                          LocalDateTime requestedAt, String reviewedBy, LocalDateTime reviewedAt, String reason) {
        this.requestId = requestId;
        this.customerId = customerId;
        this.accountType = accountType;
        this.initialDeposit = initialDeposit;
        this.employerName = employerName == null ? "" : employerName.trim();
        this.employerAddress = employerAddress == null ? "" : employerAddress.trim();
        this.status = status;
        this.requestedAt = requestedAt;
        this.reviewedBy = reviewedBy;
        this.reviewedAt = reviewedAt;
        this.reason = reason == null ? "" : reason;
    }

    /** Business rules for opening an account. Returns null if valid, otherwise the problem. */
    public static String validate(AccountType type, BigDecimal initialDeposit,
                                  String employerName, String employerAddress) {
        if (type == null) {
            return "Please choose an account type.";
        }
        BigDecimal deposit = initialDeposit == null ? BigDecimal.ZERO : initialDeposit;
        if (deposit.signum() < 0) {
            return "The initial deposit cannot be negative.";
        }
        if (type == AccountType.INVESTMENT && deposit.compareTo(InvestmentAccount.MIN_OPENING_BALANCE) < 0) {
            return "An Investment account needs an initial deposit of at least BWP 500.00.";
        }
        if (type == AccountType.CHEQUE
                && (employerName == null || employerName.isBlank()
                || employerAddress == null || employerAddress.isBlank())) {
            return "A Cheque account is only for employed people: enter the company name and company address.";
        }
        return null;
    }

    /** PENDING -> APPROVED. */
    public void approve(String staffId) {
        requirePending();
        status = RequestStatus.APPROVED;
        reviewedBy = staffId;
        reviewedAt = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    }

    /** PENDING -> REJECTED, with a reason the customer can read. */
    public void reject(String staffId, String why) {
        requirePending();
        status = RequestStatus.REJECTED;
        reviewedBy = staffId;
        reviewedAt = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        reason = why == null ? "" : why.trim();
    }

    private void requirePending() {
        if (status != RequestStatus.PENDING) {
            throw new IllegalStateException("This request has already been " + status.name().toLowerCase() + ".");
        }
    }

    public int getRequestId() { return requestId; }
    public void setRequestId(int requestId) { this.requestId = requestId; }
    public String getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName == null ? "" : customerName; }
    public AccountType getAccountType() { return accountType; }
    public BigDecimal getInitialDeposit() { return initialDeposit; }
    public String getEmployerName() { return employerName; }
    public String getEmployerAddress() { return employerAddress; }
    public RequestStatus getStatus() { return status; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public String getReviewedBy() { return reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public String getReason() { return reason; }
}
