package com.seupix.pix.repository;

import com.seupix.pix.model.PixTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositório de transações Pix.
 * Suporta consultas para extrato (US16) e histórico do tutor (US24).
 */
@Repository
public interface PixTransactionRepository extends JpaRepository<PixTransaction, UUID> {

    /** Extrato do usuário (US16) — ordenado por data decrescente */
    Page<PixTransaction> findBySenderUserIdOrderByCreatedAtDesc(UUID senderUserId, Pageable pageable);

    /** Transações por período (US24 - filtro tutor) */
    @Query("SELECT t FROM PixTransaction t WHERE t.senderUserId = :userId " +
           "AND t.createdAt BETWEEN :start AND :end ORDER BY t.createdAt DESC")
    List<PixTransaction> findByUserIdAndPeriod(
        @Param("userId") UUID userId,
        @Param("start") LocalDateTime start,
        @Param("end") LocalDateTime end);

    /** Transações suspeitas (score alto) para dashboard tutor (US25) */
    @Query("SELECT t FROM PixTransaction t WHERE t.senderUserId = :userId " +
           "AND t.fraudScore >= :minScore ORDER BY t.createdAt DESC")
    List<PixTransaction> findSuspiciousTransactions(
        @Param("userId") UUID userId,
        @Param("minScore") java.math.BigDecimal minScore);

    /** Busca por end-to-end ID */
    Optional<PixTransaction> findByEndToEndId(String endToEndId);

    /** Total gasto por período (US25 - dashboard) */
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM PixTransaction t " +
           "WHERE t.senderUserId = :userId AND t.status = 'COMPLETED' " +
           "AND t.createdAt BETWEEN :start AND :end")
    java.math.BigDecimal sumAmountByUserIdAndPeriod(
        @Param("userId") UUID userId,
        @Param("start") LocalDateTime start,
        @Param("end") LocalDateTime end);
}
