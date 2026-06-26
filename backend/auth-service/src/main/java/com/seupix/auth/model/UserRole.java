package com.seupix.auth.model;

/**
 * Papéis de usuário no SeuPix.
 *
 * - ELDERLY: Usuário idoso (persona principal)
 * - TUTOR: Contato de apoio / responsável
 * - SUPPORT_SPECIALIST: Especialista de suporte (requer MFA - US09)
 * - ADMIN: Administrador do sistema
 */
public enum UserRole {
    ELDERLY,
    TUTOR,
    SUPPORT_SPECIALIST,
    ADMIN
}
