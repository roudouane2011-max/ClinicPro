package com.clinicpro.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * One row per message the clinic tried to send (Phase 3, Item C2, spec §2
 * «سجل كامل للرسائل المرسلة»). The row is created QUEUED before the send
 * attempt and updated with the outcome, so even a failed or unconfigured
 * attempt leaves a trace — that is the point of the log.
 *
 * PRIVACY: this table NEVER stores credentials. params_summary holds only
 * the rendered template parameters (patient name, clinic, date, time);
 * error_summary holds the provider's error code + message with any secret
 * stripped by MessageService before it lands here.
 */
@Entity
@Table(name = "message_log")
@Getter
@Setter
@NoArgsConstructor
public class MessageLog {

    public enum Channel { WHATSAPP, SMS }

    public enum Kind { TEST, CONFIRMATION, REMINDER, DELAY, MANUAL }

    public enum Status { QUEUED, SENT, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id")
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id")
    private Visit visit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Channel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Kind kind;

    /** WhatsApp template name used; null for SMS. */
    @Column(name = "template_name", length = 128)
    private String templateName;

    /** Recipient in international digits form (213…), as dialled. */
    @Column(name = "recipient_phone", nullable = false, length = 32)
    private String recipientPhone;

    /** Rendered template parameters joined readably («name | clinic | date | time»). NEVER secrets. */
    @Column(name = "params_summary", length = 512)
    private String paramsSummary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status = Status.QUEUED;

    /** Provider-side message id (WhatsApp wamid…); null for SMS / failures. */
    @Column(name = "provider_message_id", length = 128)
    private String providerMessageId;

    /** Provider error code + message, truncated, credentials stripped. */
    @Column(name = "error_summary", length = 255)
    private String errorSummary;

    /** Sending user; null when the system sent it (scheduled jobs, Item C3). */
    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** When the provider accepted the message; null while QUEUED / on FAILED. */
    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
