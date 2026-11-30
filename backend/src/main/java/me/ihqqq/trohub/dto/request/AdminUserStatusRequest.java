package me.ihqqq.trohub.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminUserStatusRequest {
    boolean enabled;
    @NotBlank
    @Size(max = 500)
    String reason;
}
