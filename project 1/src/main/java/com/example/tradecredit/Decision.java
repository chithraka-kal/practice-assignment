package com.example.tradecredit;

import java.math.BigDecimal;

/**
 * Holds the result of evaluating a buyer's credit application.
 */
public class Decision {
    private final String outcome; // APPROVED, MANUAL_REVIEW, or DECLINED
    private final BigDecimal approvedLimit;
    private final String reason;

    public Decision(String outcome, BigDecimal approvedLimit, String reason) {
        this.outcome = outcome;
        this.approvedLimit = approvedLimit;
        this.reason = reason;
    }

    public String getOutcome() {
        return outcome;
    }

    public BigDecimal getApprovedLimit() {
        return approvedLimit;
    }

    public String getReason() {
        return reason;
    }
}
