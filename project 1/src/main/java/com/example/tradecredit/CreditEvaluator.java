package com.example.tradecredit;

import lombok.NonNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public class CreditEvaluator {
    private final List<CreditRule> rules;

    public CreditEvaluator(@NonNull List<CreditRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public Decision evaluate(@NonNull Buyer buyer, @NonNull BigDecimal requestedAmount) {
        if (requestedAmount.signum() <= 0) {
            throw new IllegalArgumentException("requested amount must be positive");
        }
        for (CreditRule rule : rules) {
            Optional<Decision> result = rule.check(buyer, requestedAmount);
            if (result.isPresent()) {
                return result.get();
            }
        }
        return Decision.approved(requestedAmount);
    }
}
