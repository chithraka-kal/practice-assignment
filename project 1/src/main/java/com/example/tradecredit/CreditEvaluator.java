package com.example.tradecredit;

import java.math.BigDecimal;

/**
 * Evaluates a Buyer using simple, easy-to-read credit rules.
 */
public class CreditEvaluator {

    public Decision evaluate(Buyer buyer) {
        if (buyer.getCreditScore() < 500 || buyer.getLatePayments() >= 3) {
            return new Decision("DECLINED", BigDecimal.ZERO,
                    "Credit score too low or too many late payments");
        }

        // Maximum safe exposure is 10% of annual revenue
        BigDecimal maxAllowed = buyer.getAnnualRevenue().multiply(new BigDecimal("0.10"));
        if (buyer.getRequestedAmount().compareTo(maxAllowed) > 0) {
            return new Decision("MANUAL_REVIEW", maxAllowed,
                    "Requested amount exceeds 10% of annual revenue");
        }

        if (buyer.getCreditScore() < 650 || buyer.getLatePayments() > 0) {
            return new Decision("MANUAL_REVIEW", buyer.getRequestedAmount(),
                    "Borderline credit score or minor late payment history");
        }

        return new Decision("APPROVED", buyer.getRequestedAmount(),
                "All credit checks passed");
    }
}
