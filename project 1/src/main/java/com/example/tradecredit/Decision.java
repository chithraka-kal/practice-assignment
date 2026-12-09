package com.example.tradecredit;

import java.math.BigDecimal;


public record Decision(Outcome outcome, BigDecimal approvedLimit, String reason) {

    public enum Outcome { APPROVED, MANUAL_REVIEW, DECLINED }

    public static Decision approved(BigDecimal amount) {
        return new Decision(Outcome.APPROVED, amount, "All credit checks passed");
    }

    public static Decision review(BigDecimal limit, String reason) {
        return new Decision(Outcome.MANUAL_REVIEW, limit, reason);
    }

    public static Decision declined(String reason) {
        return new Decision(Outcome.DECLINED, BigDecimal.ZERO, reason);
    }
}
