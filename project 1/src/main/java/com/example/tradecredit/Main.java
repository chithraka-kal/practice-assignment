package com.example.tradecredit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        CreditEvaluator evaluator = new CreditEvaluator(List.of(
                CreditRules.minimumScore(),
                CreditRules.latePayments(),
                CreditRules.exposureCap(),
                CreditRules.borderline()));

        try (Scanner scanner = new Scanner(System.in)) {
            String id = prompt(scanner, "Buyer ID: ");
            String name = prompt(scanner, "Buyer Name: ");
            int creditScore = Integer.parseInt(prompt(scanner, "Credit Score (300-850): "));
            BigDecimal annualRevenue = new BigDecimal(prompt(scanner, "Annual Revenue: "));
            BigDecimal requestedAmount = new BigDecimal(prompt(scanner, "Requested Amount: "));
            int latePayments = Integer.parseInt(prompt(scanner, "Late Payments (0+): "));

            Buyer buyer = new Buyer(id, name, creditScore, annualRevenue, latePayments);
            Decision d = evaluator.evaluate(buyer, requestedAmount);

            System.out.println(buyer.getName() + " -> " + d.outcome()
                    + " | limit " + d.approvedLimit() + " | " + d.reason());
        } catch (IllegalArgumentException e) {
            System.err.println("Invalid input: " + e.getMessage());
        }
    }

    private static String prompt(Scanner scanner, String label) {
        System.out.print(label);
        return scanner.nextLine().trim();
    }
}
