package com.careerfit.payment.gateway;

import java.time.LocalDateTime;

/**
 * PG 승인 결과 중 우리가 저장하는 값.
 *
 * @param paymentKey 결제 키 (취소할 때 쓴다)
 * @param method     결제 수단 (예: "카드", "간편결제")
 * @param approvedAt 승인 시각 (Asia/Seoul)
 */
public record PgApproval(String paymentKey, String method, LocalDateTime approvedAt) {
}
