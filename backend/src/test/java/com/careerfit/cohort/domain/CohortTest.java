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
        Cohort cohort = Cohort.register(1L, 12, RECRUIT_START, RECRUIT_END, START, END, 30, 10, 4_200_000L);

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
        assertInvalid(() -> Cohort.register(1L, 1, RECRUIT_START, RECRUIT_START, START, END, 30, 10, 0L));
    }

    @Test
    void 개강일과_종강일은_같아도_되지만_뒤바뀌면_안_된다() {
        Cohort.register(1L, 1, RECRUIT_START, RECRUIT_END, START, START, 30, 10, 0L);

        assertInvalid(() -> Cohort.register(1L, 1, RECRUIT_START, RECRUIT_END, END, START, 30, 10, 0L));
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

    @Test
    void 상태는_한_단계씩_앞으로만_바뀐다() {
        Cohort cohort = register(30, 10, 0L);

        cohort = cohort.changeStatus(CohortStatus.RECRUITING);
        cohort = cohort.changeStatus(CohortStatus.CLOSED);
        cohort = cohort.changeStatus(CohortStatus.IN_PROGRESS);
        cohort = cohort.changeStatus(CohortStatus.FINISHED);

        assertThat(cohort.getStatus()).isEqualTo(CohortStatus.FINISHED);
        assertThat(cohort.nextStatus()).isNull();
    }

    @Test
    void 단계를_건너뛰거나_되돌리거나_같은_상태로는_바꿀_수_없다() {
        Cohort scheduled = register(30, 10, 0L);
        Cohort recruiting = scheduled.changeStatus(CohortStatus.RECRUITING);

        assertInvalidStatus(() -> scheduled.changeStatus(CohortStatus.CLOSED));      // 건너뛰기
        assertInvalidStatus(() -> recruiting.changeStatus(CohortStatus.SCHEDULED));  // 되돌리기
        assertInvalidStatus(() -> recruiting.changeStatus(CohortStatus.RECRUITING)); // 같은 상태
    }

    @Test
    void 폐강은_관리자가_직접_바꿀_수_없다() {
        assertInvalidStatus(() -> register(30, 10, 0L).changeStatus(CohortStatus.CANCELED));
    }

    @Test
    void 종료된_기수는_더_바꿀_수_없다() {
        Cohort finished = register(30, 10, 0L).withSampleState(CohortStatus.FINISHED, 0);

        assertInvalidStatus(() -> finished.changeStatus(CohortStatus.CANCELED));
    }

    @Test
    void 수정해도_상태와_찬_자리는_그대로다() {
        Cohort cohort = register(30, 10, 4_200_000L).withSampleState(CohortStatus.RECRUITING, 22);

        Cohort changed = cohort.changeDetails(12, RECRUIT_START, RECRUIT_END, START, END, 35, 10, 3_900_000L);

        assertThat(changed.getStatus()).isEqualTo(CohortStatus.RECRUITING);
        assertThat(changed.getReservedCount()).isEqualTo(22);
        assertThat(changed.remainingSeats()).isEqualTo(13);
        assertThat(changed.getPrice()).isEqualTo(3_900_000L);
    }

    @Test
    void 정원은_찬_자리보다_적게_줄일_수_없다() {
        Cohort cohort = register(30, 10, 0L).withSampleState(CohortStatus.RECRUITING, 22);

        cohort.changeDetails(1, RECRUIT_START, RECRUIT_END, START, END, 22, 10, 0L);
        assertInvalid(() -> cohort.changeDetails(1, RECRUIT_START, RECRUIT_END, START, END, 21, 10, 0L));
    }

    @Test
    void 수정할_때도_기간_규칙을_검사한다() {
        Cohort cohort = register(30, 10, 0L);

        assertInvalid(() -> cohort.changeDetails(1, RECRUIT_END, RECRUIT_START, START, END, 30, 10, 0L));
    }

    // ---- 폐강 (FR-EXT-04) ----

    @Test
    void 모집_중이나_모집_마감인_기수는_마감_시각부터_폐강_확인_대상이다() {
        Cohort recruiting = register(30, 10, 0L).withSampleState(CohortStatus.RECRUITING, 0);
        Cohort closed = register(30, 10, 0L).withSampleState(CohortStatus.CLOSED, 0);

        assertThat(recruiting.isRecruitEndedBeforeStart(RECRUIT_END.minusSeconds(1))).isFalse();
        assertThat(recruiting.isRecruitEndedBeforeStart(RECRUIT_END)).isTrue();
        assertThat(closed.isRecruitEndedBeforeStart(RECRUIT_END)).isTrue();
    }

    @Test
    void 모집_전이거나_개강한_기수는_폐강_확인_대상이_아니다() {
        for (CohortStatus status : new CohortStatus[]{CohortStatus.SCHEDULED, CohortStatus.IN_PROGRESS,
                CohortStatus.FINISHED, CohortStatus.CANCELED}) {
            Cohort cohort = register(30, 10, 0L).withSampleState(status, 0);
            assertThat(cohort.isRecruitEndedBeforeStart(RECRUIT_END.plusDays(1))).as(status.name()).isFalse();
        }
    }

    @Test
    void 확정_인원이_최소_인원보다_적을_때만_인원_미달이다() {
        Cohort cohort = register(30, 10, 0L);

        assertThat(cohort.isBelowMinCapacity(9)).isTrue();
        assertThat(cohort.isBelowMinCapacity(10)).isFalse();
    }

    @Test
    void 모집_중이나_모집_마감인_기수만_폐강할_수_있다() {
        assertThat(register(30, 10, 0L).withSampleState(CohortStatus.RECRUITING, 0).cancel().getStatus())
                .isEqualTo(CohortStatus.CANCELED);
        assertThat(register(30, 10, 0L).withSampleState(CohortStatus.CLOSED, 0).cancel().getStatus())
                .isEqualTo(CohortStatus.CANCELED);

        assertInvalidStatus(() -> register(30, 10, 0L).cancel()); // SCHEDULED
        assertInvalidStatus(() -> register(30, 10, 0L).withSampleState(CohortStatus.IN_PROGRESS, 0).cancel());
        assertInvalidStatus(() -> register(30, 10, 0L).withSampleState(CohortStatus.CANCELED, 0).cancel());
    }

    @Test
    void 관리자_상태_변경으로는_폐강할_수_없다() {
        Cohort recruiting = register(30, 10, 0L).withSampleState(CohortStatus.RECRUITING, 0);

        assertInvalidStatus(() -> recruiting.changeStatus(CohortStatus.CANCELED));
    }

    private static void assertInvalidStatus(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.INVALID_COHORT_STATUS);
    }

    private static Cohort register(int capacity, int minCapacity, long price) {
        return Cohort.register(1L, 1, RECRUIT_START, RECRUIT_END, START, END, capacity, minCapacity, price);
    }

    private static void assertInvalid(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }
}
