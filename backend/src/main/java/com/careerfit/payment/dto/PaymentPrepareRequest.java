package com.careerfit.payment.dto;

/**
 * 결제 준비 요청 (POST /api/applications/{applicationId}/payments). 본문은 없어도 된다.
 *
 * @param couponCode 쓸 쿠폰 코드. 안 쓰면 null 또는 빈 값
 */
public record PaymentPrepareRequest(String couponCode) {

    public static final PaymentPrepareRequest NO_COUPON = new PaymentPrepareRequest(null);

    public boolean hasCoupon() {
        return couponCode != null && !couponCode.isBlank();
    }
}
