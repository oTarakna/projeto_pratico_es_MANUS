package com.seupix.auth.repository;

import com.seupix.auth.model.User;
import com.seupix.auth.model.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repositório de usuários.
 * Suporta autenticação por CPF, e-mail ou telefone (US33, US27).
 */
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    /** Busca por CPF — identificador único (RN1 US32) */
    Optional<User> findByCpf(String cpf);

    /** Busca por e-mail */
    Optional<User> findByEmail(String email);

    /** Busca por telefone */
    Optional<User> findByPhone(String phone);

    /** Autenticação por CPF, e-mail ou telefone (US33 CA1) */
    @Query("SELECT u FROM User u WHERE (u.cpf = :identifier OR u.email = :identifier OR u.phone = :identifier) AND u.active = true")
    Optional<User> findByIdentifier(@Param("identifier") String identifier);

    /** Verifica unicidade de CPF */
    boolean existsByCpf(String cpf);

    /** Verifica unicidade de e-mail */
    boolean existsByEmail(String email);

    /** Verifica unicidade de telefone */
    boolean existsByPhone(String phone);

    /** Verifica unicidade de e-mail excluindo usuário atual */
    boolean existsByEmailAndIdNot(String email, UUID id);

    /** Verifica unicidade de telefone excluindo usuário atual */
    boolean existsByPhoneAndIdNot(String phone, UUID id);

    /** Busca por papel */
    java.util.List<User> findByRole(UserRole role);
}
