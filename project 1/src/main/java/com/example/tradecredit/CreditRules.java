package com.example.tradecredit;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Optional;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CreditRules {

    private static final int MIN_SCORE = 500;
    private static final int MAX_LATE_PAYMENTS = 3;
    private static final int BORDERLINE_SCORE = 650;
    private static final BigDecimal EXPOSURE_CAP = new BigDecimal("0.10");

    public static CreditRule minimumScore() {
        return (buyer, requested) -> buyer.getCreditScore() < MIN_SCORE
                ? Optional.of(Decision.declined("Credit score below " + MIN_SCORE))
                : Optional.empty();
    }

    public static CreditRule latePayments() {
        return (buyer, requested) -> buyer.getLatePayments() >= MAX_LATE_PAYMENTS
                ? Optional.of(Decision.declined("Too many late payments"))
                : Optional.empty();
    }

    public static CreditRule exposureCap() {
        return (buyer, requested) -> {
            BigDecimal max = buyer.getAnnualRevenue().multiply(EXPOSURE_CAP);
            return requested.compareTo(max) > 0
                    ? Optional.of(Decision.review(max, "Request exceeds 10% of annual revenue"))
                    : Optional.empty();
        };
    }

    public static CreditRule borderline() {
        return (buyer, requested) ->
                buyer.getCreditScore() < BORDERLINE_SCORE || buyer.getLatePayments() > 0
                        ? Optional.of(Decision.review(requested, "Borderline score or minor late history"))
                        : Optional.empty();
    }
}
