package com.example.creditaccount;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Business logic for creating accounts, charging credit, and recording payments.
 */
@Service
public class CreditAccountService {

    private final CreditAccountRepository repository;

    public CreditAccountService(CreditAccountRepository repository) {
        this.repository = repository;
    }

    public CreditAccount createAccount(String customerName, BigDecimal creditLimit) {
        return repository.save(new CreditAccount(customerName, creditLimit));
    }

    public List<CreditAccount> getAllAccounts() {
        return repository.findAll();
    }

    public CreditAccount getAccount(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Account not found: " + id));
    }

    public CreditAccount charge(Long id, BigDecimal amount) {
        CreditAccount account = getAccount(id);
        BigDecimal newBalance = account.getBalance().add(amount);
        if (newBalance.compareTo(account.getCreditLimit()) > 0) {
            throw new IllegalStateException("Credit limit exceeded");
        }
        account.setBalance(newBalance);
        return repository.save(account);
    }

    public CreditAccount pay(Long id, BigDecimal amount) {
        CreditAccount account = getAccount(id);
        BigDecimal newBalance = account.getBalance().subtract(amount).max(BigDecimal.ZERO);
        account.setBalance(newBalance);
        return repository.save(account);
    }
}
