package com.clinicpro.repo;

import com.clinicpro.domain.MedicalAccessGrant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MedicalAccessGrantRepository extends JpaRepository<MedicalAccessGrant, Long> {

    /** The user's single active grant, with both user references fetched for DTO mapping. */
    @Query("SELECT g FROM MedicalAccessGrant g JOIN FETCH g.user JOIN FETCH g.grantedBy "
            + "LEFT JOIN FETCH g.revokedBy WHERE g.user.id = :userId AND g.revokedAt IS NULL")
    Optional<MedicalAccessGrant> findActiveByUserId(@Param("userId") Long userId);

    /** Every grant row (active + revoked history), newest first, references fetched. */
    @Query("SELECT g FROM MedicalAccessGrant g JOIN FETCH g.user JOIN FETCH g.grantedBy "
            + "LEFT JOIN FETCH g.revokedBy ORDER BY g.id DESC")
    List<MedicalAccessGrant> findAllWithUsers();

    long countByUserIdAndRevokedAtIsNotNull(Long userId);
}
