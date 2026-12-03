package com.careerfit.refund.dto;

import java.util.List;

/**
 * 관리자 결제·환불 현황 (GET /api/admin/payments).
 *
 * @param summary  목록 전체의 합계
 * @param payments 최근에 결제한 순
 */
public record AdminPaymentsResponse(Summary summary, List<AdminPaymentResponse> payments) {

    /**
     * @param paidAmount     결제액 합계 (환불된 결제 포함)
     * @param refundedAmount 환불 완료된 금액 합계
     * @param netAmount      결제액 - 환불액
     */
    public record Summary(int paymentCount, long paidAmount, long refundedAmount, long netAmount) {
    }

    public static AdminPaymentsResponse of(List<AdminPaymentResponse> payments) {
        long paid = payments.stream().mapToLong(AdminPaymentResponse::amount).sum();
        long refunded = payments.stream()
                .filter(p -> p.refund() != null && p.refund().status().equals("DONE"))
                .mapToLong(p -> p.refund().amount())
                .sum();
        return new AdminPaymentsResponse(new Summary(payments.size(), paid, refunded, paid - refunded), payments);
    }
}
