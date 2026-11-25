package com.example.creditaccount;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * REST API endpoints for managing credit accounts.
 */
@RestController
@RequestMapping("/api/accounts")
public class CreditAccountController {

    private final CreditAccountService service;

    public CreditAccountController(CreditAccountService service) {
        this.service = service;
    }

    @PostMapping
    public CreditAccount create(@RequestParam String customerName, @RequestParam BigDecimal creditLimit) {
        return service.createAccount(customerName, creditLimit);
    }

    @GetMapping
    public List<CreditAccount> list() {
        return service.getAllAccounts();
    }

    @GetMapping("/{id}")
    public CreditAccount get(@PathVariable Long id) {
        return service.getAccount(id);
    }

    @PostMapping("/{id}/charge")
    public CreditAccount charge(@PathVariable Long id, @RequestParam BigDecimal amount) {
        return service.charge(id, amount);
    }

    @PostMapping("/{id}/pay")
    public CreditAccount pay(@PathVariable Long id, @RequestParam BigDecimal amount) {
        return service.pay(id, amount);
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<String> handleError(RuntimeException ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }
}
