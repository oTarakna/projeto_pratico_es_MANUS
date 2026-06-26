package com.seupix.assisted.repository;

import com.seupix.assisted.model.SuspiciousAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Repositório de alertas de transações suspeitas.
 */
@Repository
public interface SuspiciousAlertRepository extends JpaRepository<SuspiciousAlert, UUID> {

    /** Alertas do idoso (US26 RN4 - idoso vê apenas seus próprios alertas) */
    List<SuspiciousAlert> findByElderlyUserIdOrderByCreatedAtDesc(UUID elderlyUserId);

    /** Alertas enviados pelo tutor */
    List<SuspiciousAlert> findByTutorUserIdOrderByCreatedAtDesc(UUID tutorUserId);

    /** Verificar duplicidade (US26 RN5) */
    boolean existsByTutorUserIdAndElderlyUserIdAndTransactionIdAndCreatedAtAfter(
        UUID tutorUserId, UUID elderlyUserId, UUID transactionId, LocalDateTime after);

    /** Alertas não lidos pelo idoso */
    List<SuspiciousAlert> findByElderlyUserIdAndReadByElderlyFalseOrderByCreatedAtDesc(UUID elderlyUserId);
}
