package com.seupix.account.repository;

import com.seupix.account.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositório de contas bancárias.
 */
@Repository
public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByUserIdAndActive(UUID userId, boolean active);

    Optional<Account> findByAccountNumber(String accountNumber);

    /** Busca contas com aumento de limite pendente para processamento */
    @Query("SELECT a FROM Account a WHERE a.pendingLimitIncrease IS NOT NULL " +
           "AND a.pendingLimitApprovalDate <= :now")
    List<Account> findPendingLimitIncreases(@Param("now") LocalDateTime now);
}
