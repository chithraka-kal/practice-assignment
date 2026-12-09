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
            System.out.print("Buyer ID: ");
            String id = scanner.nextLine().trim();

            System.out.print("Buyer Name: ");
            String name = scanner.nextLine().trim();

            System.out.print("Credit Score (300-850): ");
            int creditScore = Integer.parseInt(scanner.nextLine().trim());

            System.out.print("Annual Revenue: ");
            BigDecimal annualRevenue = new BigDecimal(scanner.nextLine().trim());

            System.out.print("Requested Amount: ");
            BigDecimal requestedAmount = new BigDecimal(scanner.nextLine().trim());

            System.out.print("Late Payments (0+): ");
            int latePayments = Integer.parseInt(scanner.nextLine().trim());

            Buyer buyer = new Buyer(id, name, creditScore, annualRevenue, requestedAmount, latePayments);
            Decision d = evaluator.evaluate(buyer, requestedAmount);

            System.out.println(buyer.getName() + " -> " + d.outcome()
                    + " | limit " + d.approvedLimit() + " | " + d.reason());
        } catch (IllegalArgumentException e) {
            System.err.println("Invalid input: " + e.getMessage());
        }
    }
}
