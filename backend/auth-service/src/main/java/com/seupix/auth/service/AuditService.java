package com.seupix.auth.service;

import com.seupix.auth.model.AuditLog;
import com.seupix.auth.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Serviço de auditoria para rastreabilidade de todas as ações.
 *
 * Histórias relacionadas:
 * - US09: Registro de todas as ações para auditoria
 * - US33: RN8 - Logs de auditoria
 * - US31: RN2 - Toda alteração registrada em logs
 * - US30: RN2 - Registro em logs de auditoria
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final RabbitTemplate rabbitTemplate;

    /**
     * Registra evento de auditoria.
     * Usa propagação REQUIRES_NEW para garantir que o log seja salvo
     * mesmo se a transação principal falhar.
     *
     * @param userId ID do usuário
     * @param action ação realizada
     * @param details detalhes em JSON
     * @param ipAddress IP de origem
     * @param result resultado da ação
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(UUID userId, String action, String details, String ipAddress, AuditLog.AuditResult result) {
        AuditLog auditLog = AuditLog.builder()
            .userId(userId)
            .action(action)
            .details(details)
            .ipAddress(ipAddress)
            .result(result)
            .build();

        auditLogRepository.save(auditLog);

        // Publicar evento no RabbitMQ para processamento assíncrono
        try {
            rabbitTemplate.convertAndSend("audit.log",
                String.format("{\"userId\":\"%s\",\"action\":\"%s\",\"result\":\"%s\"}",
                    userId, action, result));
        } catch (Exception e) {
            log.warn("Falha ao publicar evento de auditoria no RabbitMQ: {}", e.getMessage());
        }

        log.debug("Auditoria: userId={}, action={}, result={}", userId, action, result);
    }
}
