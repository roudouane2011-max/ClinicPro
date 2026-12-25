package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "module_licences")
@Getter
@Setter
@NoArgsConstructor
public class ModuleLicence {

    public enum ModuleCode {
        CORE, DENTAL, BOOKING_COMMS, SPECIALTIES
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "module_code", nullable = false, unique = true, length = 32)
    private ModuleCode moduleCode;

    @Column(nullable = false)
    private boolean enabled;

    @Column(length = 32)
    private String plan;

    @Column(name = "expires_at")
    private LocalDate expiresAt;

    /** Reference of the licence in DeveloperCenter (source of truth). Local table is an offline mirror. */
    @Column(name = "dc_reference", length = 128)
    private String dcReference;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
