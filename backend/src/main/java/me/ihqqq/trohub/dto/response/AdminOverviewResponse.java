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
    long lockedUsers;
    long totalTenants;
    long totalProperties;
    long totalRooms;
    long activeRooms;
    long totalContracts;
    long activeContracts;
    long totalInvoices;
    BigDecimal recordedRevenue;
    long openModerationFlags;
}
