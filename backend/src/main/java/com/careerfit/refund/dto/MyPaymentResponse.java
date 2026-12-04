package com.careerfit.refund.dto;

import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.refund.domain.Refund;
import com.careerfit.refund.domain.RefundQuote;
import java.time.LocalDateTime;

/**
 * 마이페이지 결제·환불 내역의 결제 한 건 (GET /api/me/payments, 환불 요청 응답).
 *
 * @param status           DONE(결제 완료) / PARTIAL_CANCELED(부분 환불) / CANCELED(전액 환불)
 * @param refundableAmount 지금 환불을 요청하면 돌려받는 금액. 결제 완료(DONE)이고 처리 중인 환불이 없을 때만 값이 있고,
 *                         0이면 환불할 수 없다
 * @param refundRule       적용되는 환불 규정 (예: "개강 전 · 결제액 전액 환불"). refundableAmount와 같은 때만
 * @param refund           마지막 환불 기록. 없으면 null
 */
public record MyPaymentResponse(
        long paymentId,
        long applicationId,
        String orderId,
        String orderName,
        long amount,
        String method,
        String status,
        LocalDateTime approvedAt,
        Long refundableAmount,
        String refundRule,
        RefundResponse refund
) {

    /**
     * @param id           환불 id (관리자 "다시 시도" 요청에 쓴다)
     * @param status       REQUESTED / DONE / FAILED. FAILED는 "다시 시도를 기다리는 중"이거나 needsAction이면 "처리 필요"
     * @param requestedAt  환불 요청 시각
     * @param retryCount   다시 시도한 횟수
     * @param needsAction  자동 재시도를 모두 실패해 관리자가 처리해야 하는지
     */
    public record RefundResponse(long id, long amount, String reason, String status, LocalDateTime requestedAt,
                                 LocalDateTime refundedAt, int retryCount, boolean needsAction) {

        static RefundResponse from(Refund refund) {
            return new RefundResponse(refund.getId(), refund.getAmount(), refund.getReason(),
                    refund.getStatus().name(), refund.getCreatedAt(), refund.getRefundedAt(), refund.getRetryCount(),
                    refund.needsManualAction());
        }
    }

    /**
     * @param quote  지금 환불하면 얼마인지. 결제 완료(DONE)가 아니면 null
     * @param refund 마지막 환불 기록. 없으면 null
     */
    public static MyPaymentResponse of(Payment payment, String orderName, RefundQuote quote, Refund refund) {
        boolean refundable = payment.getStatus() == PaymentStatus.DONE && quote != null
                && (refund == null || !refund.isInProgress());
        return new MyPaymentResponse(payment.getId(), payment.getApplicationId(), payment.getOrderId(), orderName,
                payment.getAmount(), payment.getMethod(), payment.getStatus().name(), payment.getApprovedAt(),
                refundable ? quote.amount() : null,
                refundable ? quote.rule().label() : null,
                refund != null ? RefundResponse.from(refund) : null);
    }
}
