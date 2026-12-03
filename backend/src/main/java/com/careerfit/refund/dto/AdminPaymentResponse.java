package com.careerfit.refund.dto;

import com.careerfit.member.domain.Member;
import com.careerfit.payment.domain.Payment;
import com.careerfit.refund.domain.Refund;
import com.careerfit.refund.dto.MyPaymentResponse.RefundResponse;
import java.time.LocalDateTime;

/**
 * 관리자 결제·환불 현황의 결제 한 건 (A-05, A-01 최근 결제).
 *
 * @param status DONE(결제 완료) / PARTIAL_CANCELED(부분 환불) / CANCELED(전액 환불)
 * @param refund 마지막 환불 기록. 없으면 null. status가 DONE인데 refund.status가 FAILED면 "환불 실패"다
 */
public record AdminPaymentResponse(
        long paymentId,
        long applicationId,
        long cohortId,
        String orderId,
        String orderName,
        Payer member,
        long amount,
        String method,
        String status,
        LocalDateTime approvedAt,
        RefundResponse refund
) {

    /** 결제한 회원 */
    public record Payer(long id, String loginId, String name) {
    }

    public static AdminPaymentResponse of(Payment payment, long cohortId, String orderName, Member member,
                                          Refund refund) {
        return new AdminPaymentResponse(payment.getId(), payment.getApplicationId(), cohortId, payment.getOrderId(),
                orderName, new Payer(member.getId(), member.getLoginId(), member.getName()), payment.getAmount(),
                payment.getMethod(), payment.getStatus().name(), payment.getApprovedAt(),
                refund != null ? RefundResponse.from(refund) : null);
    }
}
