package com.careerfit.cohort.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.cohort.repository.InMemoryCohortRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** 정원 선점·반환 (CLAUDE.md 도메인 규칙 3) */
class CohortSeatTest {

    private static Cohort cohort(int capacity) {
        return Cohort.register(1L, 12, LocalDateTime.of(2026, 12, 1, 0, 0), LocalDateTime.of(2026, 12, 31, 23, 59),
                LocalDate.of(2027, 1, 4), LocalDate.of(2027, 6, 25), capacity, 1, 1_000_000L);
    }

    @Test
    void 자리를_선점하면_찬_자리가_1_늘고_반환하면_1_준다() {
        Cohort reserved = cohort(2).reserveSeat();

        assertThat(reserved.getReservedCount()).isEqualTo(1);
        assertThat(reserved.releaseSeat().getReservedCount()).isZero();
    }

    @Test
    void 정원이_찼으면_COHORT_FULL() {
        Cohort full = cohort(1).reserveSeat();

        assertThatThrownBy(full::reserveSeat)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.COHORT_FULL);
    }

    @Test
    void 찬_자리가_없는데_반환하면_오류() {
        assertThatThrownBy(() -> cohort(1).releaseSeat()).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 저장소의_선점은_정원까지만_성공한다() {
        InMemoryCohortRepository repository = new InMemoryCohortRepository();
        long id = repository.save(cohort(2)).getId();

        assertThat(repository.reserveSeat(id)).isTrue();
        assertThat(repository.reserveSeat(id)).isTrue();
        assertThat(repository.reserveSeat(id)).isFalse();
        assertThat(repository.findById(id).orElseThrow().getReservedCount()).isEqualTo(2);
    }

    @Test
    void 관리자_수정은_그사이_바뀐_찬_자리_수를_덮어쓰지_않는다() {
        InMemoryCohortRepository repository = new InMemoryCohortRepository();
        Cohort opened = repository.save(cohort(30)); // 관리자가 수정 화면을 연 시점 (찬 자리 0)
        repository.reserveSeat(opened.getId());       // 그사이 누군가 결제를 시작했다

        Cohort edited = opened.changeDetails(12, opened.getRecruitStartAt(), opened.getRecruitEndAt(),
                opened.getStartDate(), opened.getEndDate(), 25, 1, 900_000L);
        Cohort saved = repository.update(edited);

        assertThat(saved.getCapacity()).isEqualTo(25);
        assertThat(saved.getReservedCount()).isEqualTo(1);
    }
}
