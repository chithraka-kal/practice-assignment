package com.example.tradecredit;

import java.math.BigDecimal;
import java.util.List;

/**
 * Entry point that runs sample credit applications through the evaluator.
 */
public class Main {

    public static void main(String[] args) {
        CreditEvaluator evaluator = new CreditEvaluator();

        List<CreditCase> cases = List.of(
                new CreditCase("CASE-01", new Buyer("B-01", "Strong Logistics Ltd", 780,
                        new BigDecimal("5000000"), new BigDecimal("200000"), 0)),
                new CreditCase("CASE-02", new Buyer("B-02", "Borderline Retailers", 610,
                        new BigDecimal("1000000"), new BigDecimal("50000"), 1)),
                new CreditCase("CASE-03", new Buyer("B-03", "High Risk Co", 450,
                        new BigDecimal("800000"), new BigDecimal("50000"), 4))
        );

        for (CreditCase creditCase : cases) {
            Decision decision = evaluator.evaluate(creditCase.getBuyer());
            creditCase.applyDecision(decision);

            System.out.println("========================================");
            System.out.println("Case: " + creditCase.getCaseId() + " | Buyer: " + creditCase.getBuyer().getName());
            System.out.println("Outcome: " + decision.getOutcome());
            System.out.println("Approved Limit: " + decision.getApprovedLimit());
            System.out.println("Reason: " + decision.getReason());
        }
    }
}
