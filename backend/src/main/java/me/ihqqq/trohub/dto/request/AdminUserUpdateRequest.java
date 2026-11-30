package me.ihqqq.trohub.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminUserUpdateRequest {
    @NotBlank
    @Size(max = 100)
    String fullName;

    @Email
    @Size(max = 150)
    String email;

    @Size(max = 20)
    String phone;

    @NotBlank
    @Size(max = 500)
    String reason;
}
