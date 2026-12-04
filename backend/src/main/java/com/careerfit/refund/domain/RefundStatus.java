package com.careerfit.refund.domain;

/** 환불 상태 (erd.md 1.6) */
public enum RefundStatus {
    /** 환불 요청: PG 취소를 부르기 전 */
    REQUESTED,
    /** 환불 완료 */
    DONE,
    /** PG 취소 실패. 자동으로 다시 시도하고, 3번 모두 실패하면 관리자가 처리한다 (FR-RFD-05) */
    FAILED
}
