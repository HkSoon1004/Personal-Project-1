package com.careerfit.refund.dto;

import com.careerfit.global.validation.Inputs;

/**
 * 환불 요청 (POST /api/payments/{paymentId}/refunds).
 *
 * @param reason 환불 사유. 선택, 255자 이하. 비어 있으면 "회원 요청"
 */
public record RefundRequest(String reason) {

    public static final String DEFAULT_REASON = "회원 요청";

    public RefundRequest {
        reason = (reason == null || reason.isBlank()) ? DEFAULT_REASON : Inputs.text(reason, "환불 사유", 255);
    }
}
