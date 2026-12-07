package com.careerfit.coupon.domain;

/** 쿠폰 할인 방식 (FR-EXT-03) */
public enum DiscountType {
    /** 정액: 할인 값(원)만큼 뺀다 */
    FIXED,
    /** 정률: 할인 값(%)만큼 뺀다. 원 단위 아래는 버린다 */
    RATE
}
