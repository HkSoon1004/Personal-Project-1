package com.careerfit.coupon.repository;

import com.careerfit.coupon.domain.Coupon;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 쿠폰과 쿠폰 사용 기록 저장소. 지금은 메모리 구현을 쓰고, DB를 붙일 때 JDBC 구현으로 바꾼다. */
public interface CouponRepository {

    /** 새 쿠폰을 저장한다. 코드가 겹치면 409 DUPLICATE_COUPON_CODE (DB의 uk_coupon_code). */
    Coupon save(Coupon coupon);

    Coupon update(Coupon coupon);

    Optional<Coupon> findById(long id);

    /** 코드는 저장된 형태(대문자)로 찾는다. */
    Optional<Coupon> findByCode(String code);

    /** 모든 쿠폰. 최근에 만든 순 */
    List<Coupon> findAll();

    /** 사용 중인(복원되지 않은) 사용 기록 수 */
    int countActiveUses(long couponId);

    /** 회원이 이 쿠폰을 쓰고 있는지 (복원된 기록은 빼고) */
    boolean hasActiveUse(long couponId, long memberId);

    /**
     * 쿠폰 사용 기록을 남긴다. 회원이 이미 쓰고 있거나 총 수량을 다 썼으면 남기지 않고 false.
     * 검사와 저장을 한 번에 해서, 마지막 한 장을 두 명이 동시에 쓰지 못하게 한다.
     * DB를 붙이면 쿠폰 행을 잠그고(SELECT ... FOR UPDATE) 세어 본 뒤 INSERT 한다.
     */
    boolean claim(Coupon coupon, long memberId, long paymentId, LocalDateTime now);

    /** 이 결제의 사용 기록을 복원한다. 복원할 기록이 없으면 false */
    boolean restoreByPaymentId(long paymentId, LocalDateTime now);
}
