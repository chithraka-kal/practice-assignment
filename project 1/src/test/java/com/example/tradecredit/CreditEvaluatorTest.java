package com.example.tradecredit;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CreditEvaluatorTest {

    private final CreditEvaluator evaluator = new CreditEvaluator();

    @Test
    void approvesStrongBuyer() {
        Buyer buyer = new Buyer("B-1", "Good Co", 750,
                new BigDecimal("1000000"), new BigDecimal("50000"), 0);

        Decision decision = evaluator.evaluate(buyer);

        assertEquals("APPROVED", decision.getOutcome());
        assertEquals(new BigDecimal("50000"), decision.getApprovedLimit());
    }

    @Test
    void sendsBorderlineBuyerToManualReview() {
        Buyer buyer = new Buyer("B-2", "Mid Co", 600,
                new BigDecimal("1000000"), new BigDecimal("50000"), 1);

        Decision decision = evaluator.evaluate(buyer);

        assertEquals("MANUAL_REVIEW", decision.getOutcome());
    }

    @Test
    void declinesHighRiskBuyer() {
        Buyer buyer = new Buyer("B-3", "Risky Co", 420,
                new BigDecimal("1000000"), new BigDecimal("50000"), 4);

        Decision decision = evaluator.evaluate(buyer);

        assertEquals("DECLINED", decision.getOutcome());
        assertEquals(BigDecimal.ZERO, decision.getApprovedLimit());
    }
}
