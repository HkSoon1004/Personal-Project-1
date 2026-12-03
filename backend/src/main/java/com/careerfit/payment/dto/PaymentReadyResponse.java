package com.careerfit.payment.dto;

import com.careerfit.payment.domain.Payment;
import java.time.LocalDateTime;

/**
 * 결제 준비 응답 (POST /api/applications/{applicationId}/payments).
 * 화면은 이 값으로 토스 결제창을 띄운다.
 *
 * @param orderId       서버가 만든 주문 번호
 * @param orderName     결제창에 보일 상품 이름 (예: "백엔드 자바 스프링 부트캠프 12기")
 * @param amount        결제 금액 (원). 화면은 이 금액을 그대로 결제창에 넘긴다
 * @param reservedUntil 자리 선점 만료 시각. 이때까지 결제를 마쳐야 한다
 */
public record PaymentReadyResponse(
        long paymentId,
        long applicationId,
        String orderId,
        String orderName,
        long amount,
        LocalDateTime reservedUntil
) {

    public static PaymentReadyResponse of(Payment payment, String orderName) {
        return new PaymentReadyResponse(payment.getId(), payment.getApplicationId(), payment.getOrderId(),
                orderName, payment.getAmount(), payment.getReservedUntil());
    }
}
