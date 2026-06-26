package com.seupix.auth.repository;

import com.seupix.auth.model.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Repositório de logs de auditoria.
 * Suporta consultas para US09 (Auditoria Suporte) e US34 (Exportação de Extratos).
 */
@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    /** Busca logs por usuário */
    Page<AuditLog> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    /** Busca logs por usuário e período */
    List<AuditLog> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
        UUID userId, LocalDateTime start, LocalDateTime end);

    /** Busca logs por ação */
    List<AuditLog> findByActionOrderByCreatedAtDesc(String action);

    /** Busca logs por resultado */
    List<AuditLog> findByResultOrderByCreatedAtDesc(AuditLog.AuditResult result);

    /** Busca logs de falha de login para monitoramento */
    List<AuditLog> findByUserIdAndActionAndCreatedAtAfter(
        UUID userId, String action, LocalDateTime after);
}
