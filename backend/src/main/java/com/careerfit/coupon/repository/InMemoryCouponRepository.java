package com.careerfit.coupon.repository;

import com.careerfit.coupon.domain.Coupon;
import com.careerfit.coupon.domain.MemberCoupon;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 메모리 저장소. 서버를 재시작하면 쿠폰과 사용 기록이 모두 사라진다. */
public class InMemoryCouponRepository implements CouponRepository {

    private final Map<Long, Coupon> couponsById = new HashMap<>();
    private final List<MemberCoupon> uses = new ArrayList<>();
    private long couponSequence = 0;
    private long useSequence = 0;

    @Override
    public synchronized Coupon save(Coupon coupon) {
        if (findByCode(coupon.getCode()).isPresent()) {
            throw new BusinessException(ErrorCode.DUPLICATE_COUPON_CODE);
        }
        Coupon saved = coupon.withId(++couponSequence);
        couponsById.put(saved.getId(), saved);
        return saved;
    }

    @Override
    public synchronized Coupon update(Coupon coupon) {
        if (!couponsById.containsKey(coupon.getId())) {
            throw new IllegalStateException("저장되지 않은 쿠폰입니다: " + coupon.getId());
        }
        couponsById.put(coupon.getId(), coupon);
        return coupon;
    }

    @Override
    public synchronized Optional<Coupon> findById(long id) {
        return Optional.ofNullable(couponsById.get(id));
    }

    @Override
    public synchronized Optional<Coupon> findByCode(String code) {
        return couponsById.values().stream().filter(coupon -> coupon.getCode().equals(code)).findFirst();
    }

    @Override
    public synchronized List<Coupon> findAll() {
        return couponsById.values().stream()
                .sorted(Comparator.comparing(Coupon::getId).reversed())
                .toList();
    }

    @Override
    public synchronized int countActiveUses(long couponId) {
        return (int) uses.stream().filter(use -> use.couponId() == couponId && use.isActive()).count();
    }

    @Override
    public synchronized boolean hasActiveUse(long couponId, long memberId) {
        return uses.stream().anyMatch(use -> use.couponId() == couponId && use.memberId() == memberId
                && use.isActive());
    }

    @Override
    public synchronized boolean claim(Coupon coupon, long memberId, long paymentId, LocalDateTime now) {
        if (hasActiveUse(coupon.getId(), memberId) || countActiveUses(coupon.getId()) >= coupon.getTotalQuantity()) {
            return false;
        }
        uses.add(MemberCoupon.use(coupon.getId(), memberId, paymentId, now).withId(++useSequence));
        return true;
    }

    @Override
    public synchronized boolean restoreByPaymentId(long paymentId, LocalDateTime now) {
        for (int i = 0; i < uses.size(); i++) {
            MemberCoupon use = uses.get(i);
            if (use.paymentId() == paymentId && use.isActive()) {
                uses.set(i, use.restore(now));
                return true;
            }
        }
        return false;
    }
}
