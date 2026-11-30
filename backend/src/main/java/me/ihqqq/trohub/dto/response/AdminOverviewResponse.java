package me.ihqqq.trohub.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminOverviewResponse {
    long totalUsers;
    long totalOwners;
    long totalProperties;
    long totalRooms;
    long activeRooms;
    long totalInvoices;
    long totalPayments;
    BigDecimal recordedPaymentAmount;
}
