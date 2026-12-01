package bank.model;

import java.math.BigDecimal;

public class InterestPayment {

    public enum State { IDLE, CALCULATING, ELIGIBLE, NOT_ELIGIBLE, APPLYING, APPLIED }

    private State state = State.IDLE;

    public State getState() {
        return state;
    }

    public Transaction process(Account account) {
        state = State.CALCULATING;                       // monthEndReached / admin triggers payInterest()

        if (!(account instanceof InterestBearing bearing)) {
            state = State.NOT_ELIGIBLE;                  // [!isInterestBearing]
            state = State.IDLE;                          // skipped
            return null;
        }

        BigDecimal interest = bearing.calculateInterest();
        if (interest.signum() <= 0) {
            state = State.NOT_ELIGIBLE;                  // nothing to pay on an empty balance
            state = State.IDLE;
            return null;
        }

        state = State.ELIGIBLE;                          // [isInterestBearing]
        state = State.APPLYING;                          // calculateInterest()
        account.creditInterest(interest);                // creditBalance()
        state = State.APPLIED;
        Transaction paid = account.getLastTransaction();
        state = State.IDLE;                              // cycle complete
        return paid;
    }
}
