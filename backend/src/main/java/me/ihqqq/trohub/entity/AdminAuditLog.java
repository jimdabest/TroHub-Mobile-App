package me.ihqqq.trohub.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "admin_audit_log")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminAuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    UUID id;
    UUID actorId;
    String actorUsername;
    @Column(nullable = false)
    String action;
    @Column(nullable = false)
    String targetType;
    String targetId;
    String reason;
    @Column(columnDefinition = "text")
    String beforeData;
    @Column(columnDefinition = "text")
    String afterData;
    @Column(nullable = false)
    Instant createdAt;
    @PrePersist
    void onCreate() { createdAt = Instant.now(); }
}
