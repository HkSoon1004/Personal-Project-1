package com.careerfit.cohort.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.global.error.BusinessException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** 얼리버드 가격 (FR-EXT-02): 입력 규칙과 마감 시각 경계값 */
class CohortEarlyBirdTest {

    private static final LocalDateTime RECRUIT_START = LocalDateTime.of(2026, 12, 1, 0, 0);
    private static final LocalDateTime RECRUIT_END = LocalDateTime.of(2026, 12, 31, 23, 59, 59);
    private static final LocalDateTime EARLY_BIRD_END = LocalDateTime.of(2026, 12, 10, 23, 59, 59);
    private static final long PRICE = 4_200_000L;
    private static final long EARLY_BIRD_PRICE = 3_780_000L;

    private static Cohort cohort(Long earlyBirdPrice, LocalDateTime earlyBirdEndAt) {
        return Cohort.register(1L, 12, RECRUIT_START, RECRUIT_END, LocalDate.of(2027, 1, 4),
                LocalDate.of(2027, 6, 25), 30, 10, PRICE, earlyBirdPrice, earlyBirdEndAt);
    }

    @Test
    void 얼리버드_마감_1초_전까지는_얼리버드_가격이다() {
        Cohort cohort = cohort(EARLY_BIRD_PRICE, EARLY_BIRD_END);

        assertThat(cohort.priceAt(EARLY_BIRD_END.minusSeconds(1))).isEqualTo(EARLY_BIRD_PRICE);
        assertThat(cohort.isEarlyBird(EARLY_BIRD_END.minusSeconds(1))).isTrue();
    }

    @Test
    void 얼리버드_마감_시각_정각부터는_정가다() {
        Cohort cohort = cohort(EARLY_BIRD_PRICE, EARLY_BIRD_END);

        assertThat(cohort.priceAt(EARLY_BIRD_END)).isEqualTo(PRICE);
        assertThat(cohort.isEarlyBird(EARLY_BIRD_END)).isFalse();
    }

    @Test
    void 얼리버드가_없으면_언제나_정가다() {
        Cohort cohort = cohort(null, null);

        assertThat(cohort.priceAt(RECRUIT_START)).isEqualTo(PRICE);
        assertThat(cohort.isEarlyBird(RECRUIT_START)).isFalse();
    }

    @Test
    void 얼리버드_가격과_마감_시각은_함께_넣어야_한다() {
        assertThatThrownBy(() -> cohort(EARLY_BIRD_PRICE, null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> cohort(null, EARLY_BIRD_END)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 얼리버드_가격은_0원보다_크고_정가보다_낮아야_한다() {
        assertThatThrownBy(() -> cohort(PRICE, EARLY_BIRD_END))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("정가보다 낮아야");
        assertThatThrownBy(() -> cohort(0L, EARLY_BIRD_END)).isInstanceOf(BusinessException.class);
        assertThat(cohort(PRICE - 1, EARLY_BIRD_END).getEarlyBirdPrice()).isEqualTo(PRICE - 1);
    }

    @Test
    void 얼리버드_마감은_모집_시작보다_뒤여야_한다() {
        assertThatThrownBy(() -> cohort(EARLY_BIRD_PRICE, RECRUIT_START)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 상태를_바꾸거나_자리를_잡아도_얼리버드는_그대로다() {
        Cohort cohort = cohort(EARLY_BIRD_PRICE, EARLY_BIRD_END).changeStatus(CohortStatus.RECRUITING).reserveSeat();

        assertThat(cohort.getEarlyBirdPrice()).isEqualTo(EARLY_BIRD_PRICE);
        assertThat(cohort.getEarlyBirdEndAt()).isEqualTo(EARLY_BIRD_END);
    }
}
