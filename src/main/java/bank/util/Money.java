package bank.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    public static final BigDecimal ZERO = new BigDecimal("0.00");
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000000.00");

    private Money() { }

    public static BigDecimal round(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal parsePositive(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Please enter an amount.");
        }
        String cleaned = text.trim().toUpperCase().replace("BWP", "").replace(",", "").replace(" ", "");
        BigDecimal value;
        try {
            value = new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + text.trim() + "' is not a valid amount.");
        }
        if (value.scale() > 2) {
            throw new IllegalArgumentException("Amounts can have at most 2 decimal places.");
        }
        if (value.signum() <= 0) {
            throw new IllegalArgumentException("The amount must be greater than zero.");
        }
        if (value.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("The amount is too large.");
        }
        return round(value);
    }

    public static BigDecimal parseNonNegative(String text) {
        if (text == null || text.isBlank()) {
            return ZERO;
        }
        String cleaned = text.trim().toUpperCase().replace("BWP", "").replace(",", "").replace(" ", "");
        if (cleaned.matches("0+(\\.0+)?")) {
            return ZERO;
        }
        return parsePositive(text);
    }

    public static String format(BigDecimal value) {
        return String.format("BWP %,.2f", value);
    }
}