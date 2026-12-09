package com.example.tradecredit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public class CreditEvaluator {
    private final List<CreditRule> rules;

    public CreditEvaluator(List<CreditRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public Decision evaluate(Buyer buyer, BigDecimal requestedAmount) {
        for (CreditRule rule : rules) {
            Optional<Decision> result = rule.check(buyer, requestedAmount);
            if (result.isPresent()) {
                return result.get();
            }
        }
        return Decision.approved(requestedAmount);
    }
}