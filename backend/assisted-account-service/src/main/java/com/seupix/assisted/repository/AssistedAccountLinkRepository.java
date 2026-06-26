package com.seupix.assisted.repository;

import com.seupix.assisted.model.AssistedAccountLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositório de vínculos de conta assistida.
 */
@Repository
public interface AssistedAccountLinkRepository extends JpaRepository<AssistedAccountLink, UUID> {

    List<AssistedAccountLink> findByElderlyUserIdAndStatus(
        UUID elderlyUserId, AssistedAccountLink.LinkStatus status);

    List<AssistedAccountLink> findByTutorUserIdAndStatus(
        UUID tutorUserId, AssistedAccountLink.LinkStatus status);

    Optional<AssistedAccountLink> findByElderlyUserIdAndTutorUserIdAndStatus(
        UUID elderlyUserId, UUID tutorUserId, AssistedAccountLink.LinkStatus status);

    Optional<AssistedAccountLink> findByValidationCode(String validationCode);

    boolean existsByElderlyUserIdAndStatus(UUID elderlyUserId, AssistedAccountLink.LinkStatus status);
}
