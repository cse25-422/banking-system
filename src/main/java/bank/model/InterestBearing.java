package bank.model;

import java.math.BigDecimal;

public interface InterestBearing {

    /** Monthly rate as a fraction, e.g. 0.05 means 5%. */
    BigDecimal getMonthlyRate();

    /** Interest due for one month on the current balance, rounded to 2 decimal places. */
    BigDecimal calculateInterest();
}