package com.seupix.account.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidade de contato salvo pelo usuário.
 *
 * Histórias relacionadas:
 * - US11: Salvar contato após transferência
 * - US12: Pesquisa de contatos por nome
 * - US16: Extrato com nomes amigáveis (apelido do contato)
 */
@Entity
@Table(name = "contacts",
    indexes = {
        @Index(name = "idx_contact_owner_id", columnList = "owner_user_id"),
        @Index(name = "idx_contact_pix_key", columnList = "pix_key")
    })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Contact {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** ID do usuário proprietário do contato */
    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    /** Nome completo do contato (vindo do DICT) */
    @Column(name = "full_name", nullable = false)
    private String fullName;

    /**
     * Apelido simples atribuído pelo usuário (US11 CA2).
     * Usado no extrato com nomes amigáveis (US16).
     */
    @Column(name = "nickname", length = 50)
    private String nickname;

    /** Chave Pix do contato */
    @Column(name = "pix_key", nullable = false, length = 255)
    private String pixKey;

    /** Tipo da chave Pix */
    @Enumerated(EnumType.STRING)
    @Column(name = "pix_key_type", nullable = false)
    private PixKeyType pixKeyType;

    /** CPF mascarado do contato (LGPD) */
    @Column(name = "cpf_masked", length = 14)
    private String cpfMasked;

    /** Contato marcado como favorito */
    @Column(name = "favorite", nullable = false)
    @Builder.Default
    private boolean favorite = false;

    /** Número de transferências realizadas para este contato */
    @Column(name = "transfer_count", nullable = false)
    @Builder.Default
    private int transferCount = 0;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * Retorna o nome de exibição: apelido se disponível, senão nome completo.
     * Usado em US16 (Extrato com nomes amigáveis).
     */
    public String getDisplayName() {
        return (nickname != null && !nickname.isBlank()) ? nickname : fullName;
    }

    public enum PixKeyType {
        CPF, CNPJ, EMAIL, PHONE, RANDOM
    }
}
