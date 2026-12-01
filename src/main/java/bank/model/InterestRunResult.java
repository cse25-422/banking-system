package bank.model;

import java.math.BigDecimal;
import java.util.List;

/** Outcome of one interest run: who was paid, how many were skipped and the total paid out. */
public record InterestRunResult(List<Account> credited, int skipped, BigDecimal totalPaid) { }