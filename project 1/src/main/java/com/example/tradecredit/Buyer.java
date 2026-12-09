package com.example.tradecredit;

import lombok.Value;

import java.math.BigDecimal;

@Value
public class Buyer {
    String id;
    String name;
    int creditScore;
    BigDecimal annualRevenue;
    int latePayments;

    public Buyer(String id, String name, int creditScore, BigDecimal annualRevenue, int latePayments) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("id required");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name required");
        if (creditScore < 300 || creditScore > 850) throw new IllegalArgumentException("score out of range");
        if (annualRevenue == null || annualRevenue.signum() < 0) throw new IllegalArgumentException("invalid revenue");
        if (latePayments < 0) throw new IllegalArgumentException("late payments cannot be negative");

        this.id = id;
        this.name = name;
        this.creditScore = creditScore;
        this.annualRevenue = annualRevenue;
        this.latePayments = latePayments;
    }
}
