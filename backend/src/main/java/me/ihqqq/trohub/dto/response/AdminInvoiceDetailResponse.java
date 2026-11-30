package me.ihqqq.trohub.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AdminInvoiceDetailResponse {
    InvoiceResponse invoice;
    String propertyName;
    String ownerName;
    String ownerEmail;
    String ownerPhone;
    String tenantName;
    List<PaymentResponse> payments;
    List<PaymentTransactionResponse> paymentTransactions;
}
