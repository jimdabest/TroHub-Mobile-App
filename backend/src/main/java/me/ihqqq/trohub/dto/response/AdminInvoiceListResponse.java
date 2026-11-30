package me.ihqqq.trohub.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;
import me.ihqqq.trohub.enums.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminInvoiceListResponse {
    UUID id;
    UUID propertyId;
    String propertyName;
    String ownerName;
    UUID roomId;
    String roomCode;
    String tenantName;
    LocalDate period;
    LocalDate issueDate;
    LocalDate dueDate;
    BigDecimal totalAmount;
    BigDecimal paidAmount;
    BigDecimal remainingAmount;
    InvoiceStatus status;
    boolean overdue;
}
