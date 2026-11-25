package com.example.tradecredit;

/**
 * Tracks a credit application and its evaluation decision.
 */
public class CreditCase {
    private final String caseId;
    private final Buyer buyer;
    private Decision decision;

    public CreditCase(String caseId, Buyer buyer) {
        this.caseId = caseId;
        this.buyer = buyer;
    }

    public void applyDecision(Decision decision) {
        this.decision = decision;
    }

    public String getCaseId() {
        return caseId;
    }

    public Buyer getBuyer() {
        return buyer;
    }

    public Decision getDecision() {
        return decision;
    }
}
