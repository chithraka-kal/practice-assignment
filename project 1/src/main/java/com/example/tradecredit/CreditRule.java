package com.example.tradecredit;

import java.math.BigDecimal;
import java.util.Optional;

@FunctionalInterface
public interface CreditRule {
    /** Returns a decision if this rule fires, or empty to pass to the next rule. */
    Optional<Decision> check(Buyer buyer, BigDecimal requestedAmount);
}