package com.careerfit.cohort.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CohortTest {

    private static final LocalDateTime RECRUIT_START = LocalDateTime.of(2026, 12, 1, 0, 0);
    private static final LocalDateTime RECRUIT_END = LocalDateTime.of(2026, 12, 31, 23, 59, 59);
    private static final LocalDate START = LocalDate.of(2027, 1, 4);
    private static final LocalDate END = LocalDate.of(2027, 6, 25);

    @Test
    void 새_기수는_모집_전이고_자리가_모두_남아_있다() {
        Cohort cohort = Cohort.register(1L, 12, RECRUIT_START, RECRUIT_END, START, END, 30, 10, 4_200_000L,
                FundingType.SELF);

        assertThat(cohort.getStatus()).isEqualTo(CohortStatus.SCHEDULED);
        assertThat(cohort.getReservedCount()).isZero();
        assertThat(cohort.remainingSeats()).isEqualTo(30);
    }

    @Test
    void 남은_자리는_정원에서_찬_자리를_뺀_값이다() {
        Cohort cohort = register(30, 10, 0L).withSampleState(CohortStatus.RECRUITING, 22);

        assertThat(cohort.remainingSeats()).isEqualTo(8);
    }

    @Test
    void 모집_시작과_마감이_같으면_만들_수_없다() {
        assertInvalid(() -> Cohort.register(1L, 1, RECRUIT_START, RECRUIT_START, START, END, 30, 10, 0L,
                FundingType.SELF));
    }

    @Test
    void 개강일과_종강일은_같아도_되지만_뒤바뀌면_안_된다() {
        Cohort.register(1L, 1, RECRUIT_START, RECRUIT_END, START, START, 30, 10, 0L, FundingType.SELF);

        assertInvalid(() -> Cohort.register(1L, 1, RECRUIT_START, RECRUIT_END, END, START, 30, 10, 0L,
                FundingType.SELF));
    }

    @Test
    void 최소_개강_인원은_1명_이상_정원_이하() {
        register(30, 1, 0L);
        register(30, 30, 0L);

        assertInvalid(() -> register(30, 0, 0L));
        assertInvalid(() -> register(30, 31, 0L));
    }

    @Test
    void 정원은_1명_이상() {
        register(1, 1, 0L);

        assertInvalid(() -> register(0, 1, 0L));
    }

    @Test
    void 가격은_0원_이상() {
        register(30, 10, 0L);

        assertInvalid(() -> register(30, 10, -1L));
    }

    @Test
    void 찬_자리는_정원을_넘을_수_없다() {
        Cohort cohort = register(30, 10, 0L);
        cohort.withSampleState(CohortStatus.CLOSED, 30);

        assertInvalid(() -> cohort.withSampleState(CohortStatus.CLOSED, 31));
    }

    private static Cohort register(int capacity, int minCapacity, long price) {
        return Cohort.register(1L, 1, RECRUIT_START, RECRUIT_END, START, END, capacity, minCapacity, price,
                FundingType.SELF);
    }

    private static void assertInvalid(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }
}
