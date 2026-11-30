package me.ihqqq.trohub.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;
import me.ihqqq.trohub.enums.PropertyRole;

@Data
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminPropertyRoleRequest {
    @NotNull
    PropertyRole role;
    @NotBlank
    @Size(max = 500)
    String reason;
}
