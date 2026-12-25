package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * One row of the single agenda + waiting-room flow (spec §2 Core-2,
 * architecture §2 `visits`): booked appointments and walk-in arrivals live
 * in the SAME table and are rendered on the SAME screen.
 *
 * QUEUE RULE (single flow): queue_no is a per-day sequence assigned when the
 * patient ENTERS the waiting flow, i.e. at check-in (BOOKED -> WAITING) or at
 * walk-in creation (a walk-in is born checked-in). Booking an appointment does
 * NOT consume a queue number: queue_no = max(queue_no of that visit_date) + 1.
 *
 * BOOKED is the one modelling addition to the spec's status list
 * (منتظر / في الفحص / منتهٍ / غائب): it is the pre-arrival state of an
 * appointment that has been booked but whose patient has not arrived yet.
 * Walk-ins never pass through BOOKED.
 */
@Entity
@Table(name = "visits")
@Getter
@Setter
@NoArgsConstructor
public class Visit {

    public enum VisitType {
        APPOINTMENT, WALK_IN
    }

    /**
     * Where the booking was created (Phase 3, Item C1): at the clinic desk
     * (every pre-existing creation path) or through the public booking page.
     * Rows created before this column existed read NULL and are reported as
     * DESK by the DTO.
     */
    public enum BookingSource {
        DESK, PUBLIC
    }

    public enum VisitStatus {
        /** Pre-arrival state of a booked appointment (modelling addition, see class doc). */
        BOOKED,
        WAITING,
        IN_CONSULT,
        DONE,
        NO_SHOW,
        CANCELLED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @Column(name = "visit_date", nullable = false)
    private LocalDate visitDate;

    /** Scheduled time of a booked appointment (null for walk-ins / untimed bookings). */
    @Column(name = "appointment_time")
    private LocalTime appointmentTime;

    /** Actual arrival time, set at check-in / walk-in creation (null while BOOKED). */
    @Column(name = "arrival_time")
    private LocalTime arrivalTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private VisitType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private VisitStatus status;

    /** Per-day queue sequence, assigned on entering the waiting flow (see class doc). */
    @Column(name = "queue_no")
    private Integer queueNo;

    @Column(length = 255)
    private String reason;

    /** Booking channel (Item C1). New rows default to DESK; only the public page sets PUBLIC. */
    @Enumerated(EnumType.STRING)
    @Column(name = "booking_source", length = 8)
    private BookingSource bookingSource = BookingSource.DESK;

    /** Fee snapshot in DZD taken at creation from clinic_settings.default_fee_dzd (null if unset). */
    @Column(name = "fee_dzd")
    private Integer feeDzd;

    @Column(name = "created_by")
    private Long createdBy;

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
