package me.ihqqq.trohub.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminPropertyDetailResponse {
    UUID id;
    String name;
    String address;
    String description;
    String ownerUsername;
    String ownerFullName;
    String ownerEmail;
    String ownerPhone;
    long roomCount;
    boolean active;
    Instant createdAt;
    Instant updatedAt;
}
