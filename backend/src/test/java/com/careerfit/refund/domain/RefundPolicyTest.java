package com.careerfit.refund.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/**
 * 환불 정책 경계값 테스트 (CLAUDE.md 도메인 규칙 6).
 * 기본 과정: 2027-01-04 개강, 2027-01-15 종강 → 총 12일. 1/3 = 4일, 1/2 = 6일.
 * 경과 일수는 개강일 당일을 1일로 센다.
 */
class RefundPolicyTest {

    private static final long PAID = 1_200_000L;
    private static final LocalDate START = LocalDate.of(2027, 1, 4);
    private static final LocalDate END = LocalDate.of(2027, 1, 15);

    private final RefundPolicy policy = new RefundPolicy();

    private RefundQuote on(LocalDate requestDate) {
        return policy.calculate(PAID, START, END, false, requestDate);
    }

    /** 개강일부터 elapsedDays일째 되는 날 (1이면 개강일) */
    private static LocalDate day(int elapsedDays) {
        return START.plusDays(elapsedDays - 1);
    }

    // ---- 개강 전 ----

    @Test
    void 개강_전날까지는_전액_환불() {
        assertThat(on(START.minusDays(30))).isEqualTo(new RefundQuote(PAID, RefundRule.BEFORE_START));
        assertThat(on(START.minusDays(1))).isEqualTo(new RefundQuote(PAID, RefundRule.BEFORE_START));
    }

    // ---- 1/3 경과 전: 2/3 ----

    @Test
    void 개강일_당일은_개강_후라서_3분의2_환불() {
        assertThat(on(day(1))).isEqualTo(new RefundQuote(800_000L, RefundRule.BEFORE_ONE_THIRD));
    }

    @Test
    void 경과_일수가_1_3보다_하루_적으면_3분의2_환불() {
        assertThat(on(day(3))).isEqualTo(new RefundQuote(800_000L, RefundRule.BEFORE_ONE_THIRD));
    }

    // ---- 1/3 경과 후 1/2 경과 전: 1/2 ----

    @Test
    void 경과_일수가_정확히_1_3이면_2분의1_환불() {
        assertThat(on(day(4))).isEqualTo(new RefundQuote(600_000L, RefundRule.BEFORE_HALF));
    }

    @Test
    void 경과_일수가_1_2보다_하루_적으면_2분의1_환불() {
        assertThat(on(day(5))).isEqualTo(new RefundQuote(600_000L, RefundRule.BEFORE_HALF));
    }

    // ---- 1/2 경과 후: 환불 없음 ----

    @Test
    void 경과_일수가_정확히_1_2이면_환불_없음() {
        RefundQuote quote = on(day(6));

        assertThat(quote).isEqualTo(new RefundQuote(0, RefundRule.AFTER_HALF));
        assertThat(quote.isRefundable()).isFalse();
    }

    @Test
    void 종강일과_종강_후에도_환불_없음() {
        assertThat(on(END).amount()).isZero();
        assertThat(on(END.plusDays(10)).amount()).isZero();
    }

    // ---- 폐강 ----

    @Test
    void 폐강이면_언제든_전액_환불() {
        assertThat(policy.calculate(PAID, START, END, true, day(10)))
                .isEqualTo(new RefundQuote(PAID, RefundRule.COHORT_CANCELED));
    }

    // ---- 나누어떨어지지 않는 경우 ----

    @Test
    void 총_기간이_3으로_나누어떨어지지_않아도_곱셈으로_정확히_비교한다() {
        LocalDate end = START.plusDays(9); // 총 10일: 1/3 = 3.33일, 1/2 = 5일

        assertThat(policy.calculate(PAID, START, end, false, day(3)).rule()).isEqualTo(RefundRule.BEFORE_ONE_THIRD);
        assertThat(policy.calculate(PAID, START, end, false, day(4)).rule()).isEqualTo(RefundRule.BEFORE_HALF);
        assertThat(policy.calculate(PAID, START, end, false, day(5)).rule()).isEqualTo(RefundRule.AFTER_HALF);
    }

    @Test
    void 환불액의_원_단위_아래는_버린다() {
        assertThat(policy.calculate(1_000_000L, START, END, false, day(1)).amount()).isEqualTo(666_666L);
        assertThat(policy.calculate(1_000_001L, START, END, false, day(4)).amount()).isEqualTo(500_000L);
    }
}
