package com.careerfit.coupon.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.global.error.BusinessException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** 쿠폰 (FR-EXT-03): 할인 계산, 입력 규칙, 사용 기간 경계값 */
class CouponTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 10, 0);
    private static final LocalDateTime FROM = LocalDateTime.of(2026, 12, 1, 0, 0);
    private static final LocalDateTime UNTIL = LocalDateTime.of(2026, 12, 31, 23, 59, 59);

    private static Coupon coupon(DiscountType type, long value) {
        return Coupon.create("welcome10", "신규 회원 할인", type, value, FROM, UNTIL, 100, NOW);
    }

    @Test
    void 코드는_대문자로_바꿔_저장한다() {
        assertThat(coupon(DiscountType.RATE, 10).getCode()).isEqualTo("WELCOME10");
        assertThat(Coupon.normalizeCode("  welcome10 ")).isEqualTo("WELCOME10");
    }

    @Test
    void 정액은_할인_값만큼_뺀다() {
        assertThat(coupon(DiscountType.FIXED, 300_000).discountFor(4_200_000)).isEqualTo(300_000);
    }

    @Test
    void 정률은_원_단위_아래를_버린다() {
        // 3,780,001원의 10% = 378,000.1원 → 378,000원
        assertThat(coupon(DiscountType.RATE, 10).discountFor(3_780_001)).isEqualTo(378_000);
    }

    @Test
    void 할인해도_최소_결제_금액_100원은_남긴다() {
        assertThat(coupon(DiscountType.FIXED, 1_000_000).discountFor(500_000)).isEqualTo(499_900);
        assertThat(coupon(DiscountType.FIXED, 1_000).discountFor(50)).isZero();
    }

    @Test
    void 정률은_1에서_99퍼센트_정액은_1원_이상이다() {
        assertThatThrownBy(() -> coupon(DiscountType.RATE, 0)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> coupon(DiscountType.RATE, 100)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> coupon(DiscountType.FIXED, 0)).isInstanceOf(BusinessException.class);
        assertThat(coupon(DiscountType.RATE, 99).getDiscountValue()).isEqualTo(99);
    }

    @Test
    void 코드는_영문_숫자_4에서_20자다() {
        assertThatThrownBy(() -> Coupon.create("AB1", "이름", DiscountType.RATE, 10, FROM, UNTIL, 1, NOW))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> Coupon.create("할인쿠폰", "이름", DiscountType.RATE, 10, FROM, UNTIL, 1, NOW))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 사용_기간은_시작과_마감_시각을_모두_포함한다() {
        Coupon coupon = coupon(DiscountType.RATE, 10);

        assertThat(coupon.isUsableAt(FROM.minusSeconds(1))).isFalse();
        assertThat(coupon.isUsableAt(FROM)).isTrue();
        assertThat(coupon.isUsableAt(UNTIL)).isTrue();
        assertThat(coupon.isUsableAt(UNTIL.plusSeconds(1))).isFalse();
    }

    @Test
    void 사용_중지하면_기간_안이어도_쓸_수_없다() {
        Coupon stopped = coupon(DiscountType.RATE, 10).deactivate();

        assertThat(stopped.isUsableAt(NOW)).isFalse();
        assertThat(stopped.statusAt(NOW, 0)).isEqualTo(CouponStatus.STOPPED);
    }

    @Test
    void 관리자_화면_상태는_기간과_사용_수로_정한다() {
        Coupon coupon = coupon(DiscountType.RATE, 10);

        assertThat(coupon.statusAt(FROM.minusDays(1), 0)).isEqualTo(CouponStatus.SCHEDULED);
        assertThat(coupon.statusAt(NOW, 99)).isEqualTo(CouponStatus.ACTIVE);
        assertThat(coupon.statusAt(NOW, 100)).isEqualTo(CouponStatus.SOLD_OUT);
        assertThat(coupon.statusAt(UNTIL.plusSeconds(1), 0)).isEqualTo(CouponStatus.EXPIRED);
    }
}
