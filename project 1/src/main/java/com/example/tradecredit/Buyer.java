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
