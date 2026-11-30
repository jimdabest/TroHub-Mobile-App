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
public class AdminOwnerResponse {
    UUID id;
    String username;
    String fullName;
    String phone;
    String email;
    boolean enabled;
    long propertyCount;
    long roomCount;
    Instant createdAt;
}
