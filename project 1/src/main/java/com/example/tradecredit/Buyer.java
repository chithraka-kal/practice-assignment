package com.example.tradecredit;

import java.math.BigDecimal;

/**
 * Represents a business buyer applying for trade credit.
 */
public class Buyer {
    private final String id;
    private final String name;
    private final int creditScore;
    private final BigDecimal annualRevenue;
    private final BigDecimal requestedAmount;
    private final int latePayments;

    public Buyer(String id, String name, int creditScore, BigDecimal annualRevenue,
                 BigDecimal requestedAmount, int latePayments) {

        if (id == null || id.isBlank()) throw new IllegalArgumentException("id required");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name required");
        if (creditScore < 300 || creditScore > 850) throw new IllegalArgumentException("score out of range");
        if (annualRevenue == null || annualRevenue.signum() < 0) throw new IllegalArgumentException("invalid revenue");
        if (latePayments < 0) throw new IllegalArgumentException("late payments cannot be negative");

        this.id = id;
        this.name = name;
        this.creditScore = creditScore;
        this.annualRevenue = annualRevenue;
        this.requestedAmount = requestedAmount;
        this.latePayments = latePayments;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getCreditScore() {
        return creditScore;
    }

    public BigDecimal getAnnualRevenue() {
        return annualRevenue;
    }

    public BigDecimal getRequestedAmount() {
        return requestedAmount;
    }

    public int getLatePayments() {
        return latePayments;
    }
}
