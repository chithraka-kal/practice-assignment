package com.example.creditaccount;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for saving and loading CreditAccount records.
 */
public interface CreditAccountRepository extends JpaRepository<CreditAccount, Long> {
}
