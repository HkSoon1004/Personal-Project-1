package com.careerfit.payment.dto;

import com.careerfit.global.validation.Inputs;

/**
 * 결제 승인 요청 (POST /api/payments/confirm).
 * 결제창이 성공 주소(/payments/success?paymentKey=...&orderId=...&amount=...)로 돌려보낸 값을 화면이 그대로 보낸다.
 * amount는 주소에 들어 있어 사용자가 바꿀 수 있으므로, 서버가 저장한 금액과 반드시 비교한다.
 */
public record PaymentConfirmRequest(String paymentKey, String orderId, Long amount) {

    public PaymentConfirmRequest {
        paymentKey = Inputs.text(paymentKey, "결제 키", 200);
        orderId = Inputs.text(orderId, "주문 번호", 64);
        Inputs.required(amount, "결제 금액");
        if (amount <= 0) {
            throw Inputs.invalid("결제 금액은 0원보다 커야 합니다.");
        }
    }
}
