package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Explicit, recorded permission for ONE staff user (reception / assistant)
 * to READ medical content — the exception the spec allows in Core-6
 * («لا يطّلع على المحتوى الطبي إلا بإذن صريح») and Law 18-11 art. 24.
 *
 * One row per grant event. A user has at most one ACTIVE grant
 * (revokedAt IS NULL); revoking stamps revokedAt/revokedBy and keeps the
 * row forever as the record — grants are never deleted, mirroring the
 * append-only spirit of the access log.
 *
 * A grant unlocks READS ONLY: the general consultation sheet, filled
 * specialty sheets (behind their module licence) and attachment
 * downloads. It NEVER covers the patient's secretNotes (Core-1: doctor
 * only, no exception) and never any write.
 */
@Entity
@Table(name = "medical_access_grants")
@Getter
@Setter
@NoArgsConstructor
public class MedicalAccessGrant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "granted_by", nullable = false)
    private AppUser grantedBy;

    @Column(name = "granted_at", nullable = false)
    private LocalDateTime grantedAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "revoked_by")
    private AppUser revokedBy;

    @PrePersist
    void onCreate() {
        if (grantedAt == null) {
            grantedAt = LocalDateTime.now();
        }
    }

    public boolean isActive() {
        return revokedAt == null;
    }
}
