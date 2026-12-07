package com.careerfit.payment.domain;

import com.careerfit.cohort.domain.Cohort;
import com.careerfit.coupon.domain.Coupon;
import java.time.LocalDateTime;

/**
 * 결제 금액 계산 (FR-EXT-02, 03). 정가 → 얼리버드 가격 → 쿠폰 할인 순서로 적용한다 (2026-12-07 결정).
 * 결제 준비 때 서버가 이 값으로 금액을 정해 저장하고, 승인 때는 저장된 금액과 비교한다.
 *
 * @param regularPrice      정가
 * @param earlyBirdDiscount 얼리버드 할인 (얼리버드 기간이 아니면 0)
 * @param couponDiscount    쿠폰 할인 (쿠폰이 없으면 0)
 * @param amount            최종 결제 금액
 */
public record PaymentPrice(long regularPrice, long earlyBirdDiscount, long couponDiscount, long amount) {

    /** coupon은 없으면 null */
    public static PaymentPrice of(Cohort cohort, Coupon coupon, LocalDateTime now) {
        long base = cohort.priceAt(now);
        long couponDiscount = coupon == null ? 0 : coupon.discountFor(base);
        return new PaymentPrice(cohort.getPrice(), cohort.getPrice() - base, couponDiscount, base - couponDiscount);
    }
}
