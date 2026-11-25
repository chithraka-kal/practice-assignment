package com.example.creditaccount;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
class CreditAccountControllerTest {

    @Autowired
    private CreditAccountService service;

    @Test
    void createChargeAndPayAccount() {
        CreditAccount account = service.createAccount("Acme Corp", new BigDecimal("1000.00"));

        CreditAccount charged = service.charge(account.getId(), new BigDecimal("400.00"));
        assertEquals(new BigDecimal("400.00"), charged.getBalance());

        CreditAccount paid = service.pay(account.getId(), new BigDecimal("150.00"));
        assertEquals(new BigDecimal("250.00"), paid.getBalance());
    }

    @Test
    void rejectsChargeOverLimit() {
        CreditAccount account = service.createAccount("Small Co", new BigDecimal("500.00"));

        assertThrows(IllegalStateException.class,
                () -> service.charge(account.getId(), new BigDecimal("600.00")));
    }
}
