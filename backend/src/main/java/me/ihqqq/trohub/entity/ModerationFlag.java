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
@Table(name = "moderation_flag")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ModerationFlag {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    UUID id;
    UUID userId;
    @Column(nullable = false)
    String targetType;
    String targetId;
    @Column(nullable = false)
    String severity;
    @Column(nullable = false)
    String reason;
    @Column(nullable = false)
    String status;
    UUID resolvedById;
    Instant resolvedAt;
    @Column(nullable = false)
    Instant createdAt;
    @Column(nullable = false)
    Instant updatedAt;
    @PrePersist
    void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate
    void onUpdate() { updatedAt = Instant.now(); }
}
