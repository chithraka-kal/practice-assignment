package com.example.tradecredit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

public class CreditEvaluatorTest {

    private static final Buyer GOOD_BUYER = new Buyer("B-1", "Good Co", 750, new BigDecimal("1000000"), 0);
    private static final BigDecimal AMOUNT = new BigDecimal("50000");

    public static void main(String[] args) {
        int passed = 0;
        Runnable[] tests = {
                CreditEvaluatorTest::firstRuleThatFiresWinsAndLaterRulesAreSkipped,
                CreditEvaluatorTest::approvesWhenNoRuleFires,
                CreditEvaluatorTest::declinesJustBelowMinimumScore,
                CreditEvaluatorTest::passesAtMinimumScore,
                CreditEvaluatorTest::sendsLargeRequestToReviewWithCappedLimit
        };

        for (Runnable test : tests) {
            test.run();
            passed++;
        }
        System.out.println("All " + passed + " tests passed.");
    }

    private static void firstRuleThatFiresWinsAndLaterRulesAreSkipped() {
        AtomicBoolean secondCalled = new AtomicBoolean(false);
        CreditRule first = (b, a) -> Optional.of(Decision.declined("first"));
        CreditRule second = (b, a) -> { secondCalled.set(true); return Optional.empty(); };

        Decision d = new CreditEvaluator(List.of(first, second)).evaluate(GOOD_BUYER, AMOUNT);

        assertEquals("first", d.reason(), "first rule reason");
        assertTrue(!secondCalled.get(), "second rule should be skipped");
    }

    private static void approvesWhenNoRuleFires() {
        Decision d = new CreditEvaluator(List.of(CreditRules.minimumScore())).evaluate(GOOD_BUYER, AMOUNT);
        assertEquals(Decision.Outcome.APPROVED, d.outcome(), "expected APPROVED");
    }

    private static void declinesJustBelowMinimumScore() {
        Buyer b = new Buyer("B-2", "Low Co", 499, new BigDecimal("1000000"), 0);
        assertTrue(CreditRules.minimumScore().check(b, AMOUNT).isPresent(), "score 499 should fail");
    }

    private static void passesAtMinimumScore() {
        Buyer b = new Buyer("B-3", "Edge Co", 500, new BigDecimal("1000000"), 0);
        assertTrue(CreditRules.minimumScore().check(b, AMOUNT).isEmpty(), "score 500 should pass");
    }

    private static void sendsLargeRequestToReviewWithCappedLimit() {
        Decision d = CreditRules.exposureCap().check(GOOD_BUYER, new BigDecimal("200000")).orElseThrow();
        assertEquals(Decision.Outcome.MANUAL_REVIEW, d.outcome(), "expected MANUAL_REVIEW");
        assertEquals(0, new BigDecimal("100000").compareTo(d.approvedLimit()), "expected 100000 cap");
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + " — expected: " + expected + ", actual: " + actual);
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
