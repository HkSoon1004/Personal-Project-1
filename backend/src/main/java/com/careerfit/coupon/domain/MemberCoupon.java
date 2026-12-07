package com.careerfit.coupon.domain;

import java.time.LocalDateTime;

/**
 * 쿠폰 사용 기록 (member_coupon 테이블). 결제 승인 직전에 만들고, 승인에 실패하거나 전액 환불되면 복원한다.
 * 복원된 기록(restoredAt이 있음)은 1인 1회·총 수량 계산에서 빠진다. 그래서 같은 회원이 쿠폰을 다시 쓸 수 있다.
 */
public record MemberCoupon(
        Long id,
        long couponId,
        long memberId,
        long paymentId,
        LocalDateTime usedAt,
        /** 복원 시각. 아직 사용 중이면 null */
        LocalDateTime restoredAt
) {

    public static MemberCoupon use(long couponId, long memberId, long paymentId, LocalDateTime now) {
        return new MemberCoupon(null, couponId, memberId, paymentId, now, null);
    }

    public boolean isActive() {
        return restoredAt == null;
    }

    public MemberCoupon restore(LocalDateTime now) {
        return new MemberCoupon(id, couponId, memberId, paymentId, usedAt, now);
    }

    public MemberCoupon withId(long id) {
        return new MemberCoupon(id, couponId, memberId, paymentId, usedAt, restoredAt);
    }
}
