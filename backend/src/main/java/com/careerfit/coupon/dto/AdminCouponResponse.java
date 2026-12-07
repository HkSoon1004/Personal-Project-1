package com.careerfit.coupon.dto;

import com.careerfit.coupon.domain.Coupon;
import com.careerfit.coupon.domain.CouponStatus;
import java.time.LocalDateTime;

/**
 * 관리자 쿠폰 정보 (A-06).
 *
 * @param usedCount 지금 쓰이고 있는 수 (복원된 사용은 빼고)
 * @param status    SCHEDULED / ACTIVE / SOLD_OUT / EXPIRED / STOPPED
 */
public record AdminCouponResponse(
        long id,
        String code,
        String name,
        String discountType,
        long discountValue,
        LocalDateTime validFrom,
        LocalDateTime validUntil,
        int totalQuantity,
        int usedCount,
        String status
) {

    public static AdminCouponResponse of(Coupon coupon, int usedCount, CouponStatus status) {
        return new AdminCouponResponse(coupon.getId(), coupon.getCode(), coupon.getName(),
                coupon.getDiscountType().name(), coupon.getDiscountValue(), coupon.getValidFrom(),
                coupon.getValidUntil(), coupon.getTotalQuantity(), usedCount, status.name());
    }
}
