package com.careerfit.coupon.domain;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 쿠폰 (coupon 테이블, FR-EXT-03). 관리자가 코드를 만들면 회원이 결제 화면에서 코드를 입력해 쓴다.
 * 한 회원은 같은 쿠폰을 한 번만 쓸 수 있고, 모든 회원을 합쳐 총 수량까지 쓸 수 있다 (사용 기록은 MemberCoupon).
 * 이미 쓰인 쿠폰의 할인 값이 바뀌면 헷갈리므로 수정은 없고, 사용 중지만 할 수 있다 (2026-12-07 결정).
 */
public class Coupon {

    /** 쿠폰을 써도 남겨야 하는 최소 결제 금액 (원). 결제 금액이 0원이면 PG 결제를 할 수 없다 */
    public static final long MIN_PAYMENT_AMOUNT = 100;

    /** 코드: 영문 대문자·숫자·-·_ 4~20자 (입력은 소문자도 받아 대문자로 바꾼다) */
    private static final Pattern CODE_PATTERN = Pattern.compile("[A-Z0-9_-]{4,20}");

    private final Long id;
    private final String code;
    /** 관리자·회원에게 보여 줄 이름 (예: "신규 회원 10% 할인") */
    private final String name;
    private final DiscountType discountType;
    /** 정액이면 원, 정률이면 % (1~99) */
    private final long discountValue;
    /** 사용 시작 시각 (포함) */
    private final LocalDateTime validFrom;
    /** 사용 마감 시각 (포함) */
    private final LocalDateTime validUntil;
    /** 모든 회원을 합쳐 쓸 수 있는 수 */
    private final int totalQuantity;
    /** 관리자가 사용 중지하면 false */
    private final boolean active;
    private final LocalDateTime createdAt;

    private Coupon(Long id, String code, String name, DiscountType discountType, long discountValue,
                   LocalDateTime validFrom, LocalDateTime validUntil, int totalQuantity, boolean active,
                   LocalDateTime createdAt) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.discountType = discountType;
        this.discountValue = discountValue;
        this.validFrom = validFrom;
        this.validUntil = validUntil;
        this.totalQuantity = totalQuantity;
        this.active = active;
        this.createdAt = createdAt;
    }

    /** 새 쿠폰. 규칙에 맞지 않으면 400 INVALID_INPUT */
    public static Coupon create(String code, String name, DiscountType discountType, long discountValue,
                                LocalDateTime validFrom, LocalDateTime validUntil, int totalQuantity,
                                LocalDateTime now) {
        String normalized = normalizeCode(code);
        if (!CODE_PATTERN.matcher(normalized).matches()) {
            throw invalid("쿠폰 코드는 영문·숫자·-·_ 4~20자로 입력해 주세요.");
        }
        if (discountType == DiscountType.RATE && (discountValue < 1 || discountValue > 99)) {
            throw invalid("정률 할인은 1~99%로 입력해 주세요.");
        }
        if (discountType == DiscountType.FIXED && discountValue < 1) {
            throw invalid("정액 할인은 1원 이상으로 입력해 주세요.");
        }
        if (!validFrom.isBefore(validUntil)) {
            throw invalid("사용 시작은 사용 마감보다 앞서야 합니다.");
        }
        if (totalQuantity < 1) {
            throw invalid("총 수량은 1개 이상이어야 합니다.");
        }
        return new Coupon(null, normalized, name, discountType, discountValue, validFrom, validUntil,
                totalQuantity, true, now);
    }

    /** 회원이 입력한 코드를 저장된 형태로 바꾼다 (앞뒤 공백 제거, 대문자) */
    public static String normalizeCode(String code) {
        return code == null ? "" : code.strip().toUpperCase(Locale.ROOT);
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.INVALID_INPUT, message);
    }

    /** 사용 중지. 이미 이 쿠폰으로 결제한 건은 그대로 둔다. */
    public Coupon deactivate() {
        return new Coupon(id, code, name, discountType, discountValue, validFrom, validUntil, totalQuantity,
                false, createdAt);
    }

    public Coupon withId(long id) {
        return new Coupon(id, code, name, discountType, discountValue, validFrom, validUntil, totalQuantity,
                active, createdAt);
    }

    /** 지금 쓸 수 있는 기간이고 사용 중지되지 않았는지 (수량은 따로 확인한다) */
    public boolean isUsableAt(LocalDateTime now) {
        return active && !now.isBefore(validFrom) && !now.isAfter(validUntil);
    }

    /** 관리자 화면용 상태 */
    public CouponStatus statusAt(LocalDateTime now, int usedCount) {
        if (!active) {
            return CouponStatus.STOPPED;
        }
        if (now.isAfter(validUntil)) {
            return CouponStatus.EXPIRED;
        }
        if (now.isBefore(validFrom)) {
            return CouponStatus.SCHEDULED;
        }
        return usedCount >= totalQuantity ? CouponStatus.SOLD_OUT : CouponStatus.ACTIVE;
    }

    /**
     * price(얼리버드가 적용된 수강료)에서 빼 줄 할인 금액. 정률은 원 단위 아래를 버린다.
     * 할인 뒤에도 최소 결제 금액(100원)은 남긴다.
     */
    public long discountFor(long price) {
        long discount = discountType == DiscountType.FIXED ? discountValue : price * discountValue / 100;
        return Math.max(0, Math.min(discount, price - MIN_PAYMENT_AMOUNT));
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public DiscountType getDiscountType() {
        return discountType;
    }

    public long getDiscountValue() {
        return discountValue;
    }

    public LocalDateTime getValidFrom() {
        return validFrom;
    }

    public LocalDateTime getValidUntil() {
        return validUntil;
    }

    public int getTotalQuantity() {
        return totalQuantity;
    }

    public boolean isActive() {
        return active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
