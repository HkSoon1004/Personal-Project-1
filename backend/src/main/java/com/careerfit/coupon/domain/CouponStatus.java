package com.careerfit.coupon.domain;

/** 관리자 화면(A-06)에 보여 줄 쿠폰 상태. 저장하지 않고 지금 시각과 사용 수로 계산한다. */
public enum CouponStatus {
    /** 사용 기간 전 */
    SCHEDULED,
    /** 지금 쓸 수 있음 */
    ACTIVE,
    /** 총 수량을 모두 씀 */
    SOLD_OUT,
    /** 사용 기간이 지남 */
    EXPIRED,
    /** 관리자가 사용 중지함 */
    STOPPED
}
