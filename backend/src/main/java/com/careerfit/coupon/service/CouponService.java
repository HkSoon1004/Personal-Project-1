package com.careerfit.coupon.service;

import com.careerfit.coupon.domain.Coupon;
import com.careerfit.coupon.dto.AdminCouponResponse;
import com.careerfit.coupon.dto.CouponRequest;
import com.careerfit.coupon.repository.CouponRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 쿠폰 (FR-EXT-03): 관리자 목록·등록·사용 중지(A-06)와, 결제에서 쓰는 쿠폰 확인·사용·복원.
 *
 * <h2>언제 "사용"이 되나 (2026-12-07 결정)</h2>
 * 결제 준비 때는 쿠폰을 확인만 하고, 결제 승인 직전(PG 승인 호출 전)에 사용 기록을 남긴다.
 * 승인에 실패하면 기록을 복원하고, 선점이 만료된 결제는 기록이 아예 없다. 그래서 결제를 끝내지 못한 쿠폰은 다시 쓸 수 있다.
 * 결제 후에는 전액 환불(개강 전 환불·폐강)일 때만 복원하고, 부분 환불은 사용한 것으로 둔다.
 */
public class CouponService {

    private final CouponRepository couponRepository;
    private final Clock clock;

    public CouponService(CouponRepository couponRepository, Clock clock) {
        this.couponRepository = couponRepository;
        this.clock = clock;
    }

    public List<AdminCouponResponse> getCoupons() {
        LocalDateTime now = now();
        return couponRepository.findAll().stream().map(coupon -> toResponse(coupon, now)).toList();
    }

    public AdminCouponResponse register(CouponRequest request) {
        LocalDateTime now = now();
        Coupon coupon = Coupon.create(request.code(), request.name(), request.discountType(),
                request.discountValue(), request.validFrom(), request.validUntil(), request.totalQuantity(), now);
        return toResponse(couponRepository.save(coupon), now);
    }

    /** 사용 중지. 이미 중지된 쿠폰이면 그대로 돌려준다. */
    public AdminCouponResponse deactivate(long couponId) {
        Coupon coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "쿠폰을 찾을 수 없습니다."));
        return toResponse(couponRepository.update(coupon.deactivate()), now());
    }

    /**
     * 회원이 입력한 코드로 지금 쓸 수 있는 쿠폰을 찾는다. 쓸 수 없으면 400 COUPON_NOT_AVAILABLE과 이유.
     * (없는 코드, 사용 기간이 아님·중지됨, 이미 사용함, 모두 소진됨)
     */
    public Coupon findUsable(String code, long memberId) {
        Coupon coupon = couponRepository.findByCode(Coupon.normalizeCode(code))
                .orElseThrow(() -> notAvailable("없는 쿠폰 코드입니다."));
        if (!coupon.isUsableAt(now())) {
            throw notAvailable("사용 기간이 아니거나 사용이 중지된 쿠폰입니다.");
        }
        if (couponRepository.hasActiveUse(coupon.getId(), memberId)) {
            throw notAvailable("이미 사용한 쿠폰입니다.");
        }
        if (couponRepository.countActiveUses(coupon.getId()) >= coupon.getTotalQuantity()) {
            throw notAvailable("모두 소진된 쿠폰입니다.");
        }
        return coupon;
    }

    /** 결제 승인 직전에 사용 기록을 남긴다. 그사이 다 쓰였거나 다른 결제에서 이미 썼으면 false */
    public boolean use(long couponId, long memberId, long paymentId) {
        Coupon coupon = couponRepository.findById(couponId).orElseThrow();
        return couponRepository.claim(coupon, memberId, paymentId, now());
    }

    /** 결제의 쿠폰 사용을 되돌린다 (승인 실패, 전액 환불). 쿠폰을 쓰지 않은 결제면 아무것도 하지 않는다. */
    public void restore(long paymentId) {
        couponRepository.restoreByPaymentId(paymentId, now());
    }

    private AdminCouponResponse toResponse(Coupon coupon, LocalDateTime now) {
        int used = couponRepository.countActiveUses(coupon.getId());
        return AdminCouponResponse.of(coupon, used, coupon.statusAt(now, used));
    }

    private static BusinessException notAvailable(String message) {
        return new BusinessException(ErrorCode.COUPON_NOT_AVAILABLE, message);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
