package com.careerfit.coupon.dto;

import static com.careerfit.global.validation.Inputs.required;
import static com.careerfit.global.validation.Inputs.text;

import com.careerfit.coupon.domain.DiscountType;
import java.time.LocalDateTime;

/**
 * 관리자 쿠폰 등록 요청 (POST /api/admin/coupons). 빠진 값만 여기서 검사하고, 할인 값·기간 규칙은 Coupon이 검사한다.
 *
 * @param discountValue 정액이면 원, 정률이면 %
 */
public record CouponRequest(
        String code,
        String name,
        DiscountType discountType,
        Long discountValue,
        LocalDateTime validFrom,
        LocalDateTime validUntil,
        Integer totalQuantity
) {

    public CouponRequest {
        required(code, "쿠폰 코드");
        name = text(name, "쿠폰 이름", 50);
        required(discountType, "할인 방식");
        required(discountValue, "할인 값");
        required(validFrom, "사용 시작");
        required(validUntil, "사용 마감");
        required(totalQuantity, "총 수량");
    }
}
