package com.careerfit.refund.domain;

/** 환불 상태 (erd.md 1.6) */
public enum RefundStatus {
    /** 환불 요청: PG 취소를 부르기 전 */
    REQUESTED,
    /** 환불 완료 */
    DONE,
    /** PG 취소 실패. 재시도는 2차(FR-RFD-05)에서 한다 */
    FAILED
}
