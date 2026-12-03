package com.careerfit.payment.domain;

import java.util.Set;

/**
 * 결제 상태 (erd.md 1.5). 결제 시도 한 번이 결제 한 건이다.
 *
 * <pre>
 * READY → DONE | FAILED | EXPIRED
 * DONE  → CANCELED | PARTIAL_CANCELED   (환불, M4 5단계)
 * FAILED, EXPIRED, CANCELED, PARTIAL_CANCELED : 종료 상태
 * </pre>
 *
 * 자리(reserved_count)와의 관계는 db-design.md 8.1을 본다.
 * READY는 자리를 선점 중이고, DONE은 자리를 확정했다. 나머지 상태는 자리를 갖지 않는다.
 */
public enum PaymentStatus {
    /** 결제 준비: 주문 번호를 만들고 자리를 10분 동안 잡아 둔 상태 */
    READY,
    /** 결제 승인 완료 */
    DONE,
    /** 부분 환불 */
    PARTIAL_CANCELED,
    /** 전액 환불 */
    CANCELED,
    /** 실패 (PG 거절, 새 결제 시도로 대체 등) */
    FAILED,
    /** 10분 안에 승인되지 않아 선점이 풀림 */
    EXPIRED;

    public Set<PaymentStatus> nextStatuses() {
        return switch (this) {
            case READY -> Set.of(DONE, FAILED, EXPIRED);
            case DONE -> Set.of(CANCELED, PARTIAL_CANCELED);
            case PARTIAL_CANCELED, CANCELED, FAILED, EXPIRED -> Set.of();
        };
    }

    public boolean canChangeTo(PaymentStatus target) {
        return nextStatuses().contains(target);
    }
}
