package me.ihqqq.trohub.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;
import me.ihqqq.trohub.enums.Role;

import java.time.Instant;
import java.util.UUID;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminUserResponse {
    UUID id;
    String username;
    String fullName;
    String phone;
    String email;
    Role role;
    boolean enabled;
    Instant createdAt;
    Instant updatedAt;
    List<AdminPropertyRoleResponse> propertyRoles;
}
