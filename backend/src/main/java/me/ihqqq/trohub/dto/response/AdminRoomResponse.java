package me.ihqqq.trohub.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;
import me.ihqqq.trohub.enums.RoomStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminRoomResponse {
    UUID id;
    UUID propertyId;
    String propertyName;
    String code;
    String block;
    Integer floor;
    BigDecimal areaM2;
    BigDecimal price;
    RoomStatus status;
    String description;
    UUID activeContractId;
    String activeTenantName;
    LocalDate activeContractStartDate;
    LocalDate activeContractEndDate;
    Instant createdAt;
    Instant updatedAt;
}
