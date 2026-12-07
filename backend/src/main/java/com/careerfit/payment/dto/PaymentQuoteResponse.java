package com.careerfit.payment.dto;

import com.careerfit.coupon.domain.Coupon;
import com.careerfit.payment.domain.PaymentPrice;
import java.time.LocalDateTime;

/**
 * 결제 금액 미리 보기 (GET /api/applications/{applicationId}/payment-quote?couponCode=). 결제 화면(U-08)의 금액 요약에 쓴다.
 * 실제 결제 금액은 결제 준비 때 다시 계산하므로, 그사이 얼리버드가 끝나면 금액이 달라질 수 있다.
 *
 * @param earlyBirdEndAt 얼리버드 기간이면 마감 시각, 아니면 null
 * @param couponCode     적용한 쿠폰 코드 (대문자). 쿠폰이 없으면 null
 */
public record PaymentQuoteResponse(
        long regularPrice,
        long earlyBirdDiscount,
        LocalDateTime earlyBirdEndAt,
        String couponCode,
        String couponName,
        long couponDiscount,
        long amount
) {

    public static PaymentQuoteResponse of(PaymentPrice price, LocalDateTime earlyBirdEndAt, Coupon coupon) {
        return new PaymentQuoteResponse(price.regularPrice(), price.earlyBirdDiscount(),
                price.earlyBirdDiscount() > 0 ? earlyBirdEndAt : null,
                coupon == null ? null : coupon.getCode(), coupon == null ? null : coupon.getName(),
                price.couponDiscount(), price.amount());
    }
}
