package com.careerfit.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerfit.cohort.domain.Cohort;
import com.careerfit.coupon.domain.Coupon;
import com.careerfit.coupon.domain.DiscountType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** 결제 금액 계산: 정가 → 얼리버드 → 쿠폰 순서 */
class PaymentPriceTest {

    private static final LocalDateTime EARLY_BIRD_END = LocalDateTime.of(2026, 12, 10, 23, 59, 59);
    private static final Cohort COHORT = Cohort.register(1L, 12, LocalDateTime.of(2026, 12, 1, 0, 0),
            LocalDateTime.of(2026, 12, 31, 23, 59, 59), LocalDate.of(2027, 1, 4), LocalDate.of(2027, 6, 25),
            30, 10, 4_200_000L, 3_780_000L, EARLY_BIRD_END);
    private static final Coupon RATE_10 = Coupon.create("WELCOME10", "10% 할인", DiscountType.RATE, 10,
            LocalDateTime.of(2026, 12, 1, 0, 0), LocalDateTime.of(2027, 3, 1, 0, 0), 100,
            LocalDateTime.of(2026, 12, 1, 0, 0));

    @Test
    void 얼리버드_기간에는_얼리버드_가격에서_쿠폰_할인을_계산한다() {
        PaymentPrice price = PaymentPrice.of(COHORT, RATE_10, EARLY_BIRD_END.minusDays(1));

        assertThat(price).isEqualTo(new PaymentPrice(4_200_000, 420_000, 378_000, 3_402_000));
    }

    @Test
    void 얼리버드가_끝나면_정가에서_쿠폰_할인을_계산한다() {
        PaymentPrice price = PaymentPrice.of(COHORT, RATE_10, EARLY_BIRD_END);

        assertThat(price).isEqualTo(new PaymentPrice(4_200_000, 0, 420_000, 3_780_000));
    }

    @Test
    void 쿠폰이_없으면_할인은_얼리버드뿐이다() {
        PaymentPrice price = PaymentPrice.of(COHORT, null, EARLY_BIRD_END.minusDays(1));

        assertThat(price).isEqualTo(new PaymentPrice(4_200_000, 420_000, 0, 3_780_000));
    }
}
