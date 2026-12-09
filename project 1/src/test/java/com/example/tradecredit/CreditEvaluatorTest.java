package com.example.tradecredit;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class CreditEvaluatorTest {

    private final Buyer goodBuyer = new Buyer("B-1", "Good Co", 750, new BigDecimal("1000000"), BigDecimal.ZERO, 0);
    private final BigDecimal amount = new BigDecimal("50000");

    @Test
    void firstRuleThatFiresWinsAndLaterRulesAreSkipped() {
        AtomicBoolean secondCalled = new AtomicBoolean(false);
        CreditRule first = (b, a) -> Optional.of(Decision.declined("first"));
        CreditRule second = (b, a) -> { secondCalled.set(true); return Optional.empty(); };

        Decision d = new CreditEvaluator(List.of(first, second)).evaluate(goodBuyer, amount);

        assertEquals("first", d.reason());
        assertFalse(secondCalled.get());
    }

    @Test
    void approvesWhenNoRuleFires() {
        Decision d = new CreditEvaluator(List.of(CreditRules.minimumScore())).evaluate(goodBuyer, amount);
        assertEquals(Decision.Outcome.APPROVED, d.outcome());
    }

    @Test
    void declinesJustBelowMinimumScore() {
        Buyer b = new Buyer("B-2", "Low Co", 499, new BigDecimal("1000000"), BigDecimal.ZERO, 0);
        assertTrue(CreditRules.minimumScore().check(b, amount).isPresent());
    }

    @Test
    void passesAtMinimumScore() {
        Buyer b = new Buyer("B-3", "Edge Co", 500, new BigDecimal("1000000"), BigDecimal.ZERO, 0);
        assertTrue(CreditRules.minimumScore().check(b, amount).isEmpty());
    }

    @Test
    void sendsLargeRequestToReviewWithCappedLimit() {
        Decision d = CreditRules.exposureCap().check(goodBuyer, new BigDecimal("200000")).orElseThrow();
        assertEquals(Decision.Outcome.MANUAL_REVIEW, d.outcome());
        assertEquals(0, new BigDecimal("100000").compareTo(d.approvedLimit()));
    }
}