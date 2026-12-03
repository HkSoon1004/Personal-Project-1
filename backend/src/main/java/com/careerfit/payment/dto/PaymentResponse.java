package com.careerfit.payment.dto;

import com.careerfit.application.domain.CohortApplication;
import com.careerfit.payment.domain.Payment;
import java.time.LocalDateTime;

/**
 * 결제 승인 결과 (POST /api/payments/confirm). 결제 결과 화면(U-09)이 보여 준다.
 *
 * @param method            결제 수단 (예: "카드")
 * @param applicationStatus 지원서 상태. 승인되면 CONFIRMED(수강 확정)
 */
public record PaymentResponse(
        long paymentId,
        long applicationId,
        String orderId,
        String orderName,
        long amount,
        String status,
        String method,
        LocalDateTime approvedAt,
        String applicationStatus
) {

    public static PaymentResponse of(Payment payment, CohortApplication application, String orderName) {
        return new PaymentResponse(payment.getId(), payment.getApplicationId(), payment.getOrderId(), orderName,
                payment.getAmount(), payment.getStatus().name(), payment.getMethod(), payment.getApprovedAt(),
                application.getStatus().name());
    }
}
