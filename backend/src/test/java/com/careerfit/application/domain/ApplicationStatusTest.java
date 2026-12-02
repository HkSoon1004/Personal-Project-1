package com.careerfit.application.domain;

import static com.careerfit.application.domain.ApplicationStatus.ACCEPTED;
import static com.careerfit.application.domain.ApplicationStatus.CANCELED;
import static com.careerfit.application.domain.ApplicationStatus.COMPLETED;
import static com.careerfit.application.domain.ApplicationStatus.CONFIRMED;
import static com.careerfit.application.domain.ApplicationStatus.EXPIRED;
import static com.careerfit.application.domain.ApplicationStatus.REFUNDED;
import static com.careerfit.application.domain.ApplicationStatus.REJECTED;
import static com.careerfit.application.domain.ApplicationStatus.SUBMITTED;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 상태 머신(REQUIREMENTS.md 5장)을 표 그대로 옮겨 두고, 모든 (현재 상태, 다음 상태) 쌍을 확인한다. */
class ApplicationStatusTest {

    /** 허용되는 전이 전체. 여기에 없는 쌍은 모두 거부되어야 한다. */
    private static final Map<ApplicationStatus, Set<ApplicationStatus>> ALLOWED = Map.of(
            SUBMITTED, Set.of(ACCEPTED, REJECTED, CANCELED),
            ACCEPTED, Set.of(CONFIRMED, EXPIRED),
            CONFIRMED, Set.of(REFUNDED, COMPLETED),
            COMPLETED, Set.of(),
            CANCELED, Set.of(),
            REJECTED, Set.of(),
            EXPIRED, Set.of(),
            REFUNDED, Set.of()
    );

    @Test
    void 모든_상태_쌍에_대해_허용된_전이만_가능하다() {
        assertThat(ALLOWED.keySet()).containsExactlyInAnyOrder(ApplicationStatus.values());

        for (ApplicationStatus from : ApplicationStatus.values()) {
            for (ApplicationStatus to : ApplicationStatus.values()) {
                assertThat(from.canChangeTo(to))
                        .as("%s → %s", from, to)
                        .isEqualTo(ALLOWED.get(from).contains(to));
            }
        }
    }

    @Test
    void 종료_상태는_취소_불합격_만료_환불_수료다() {
        assertThat(ApplicationStatus.values())
                .filteredOn(ApplicationStatus::isFinal)
                .containsExactlyInAnyOrder(CANCELED, REJECTED, EXPIRED, REFUNDED, COMPLETED);
    }

    @Test
    void 같은_상태로는_바꿀_수_없다() {
        for (ApplicationStatus status : ApplicationStatus.values()) {
            assertThat(status.canChangeTo(status)).as(status.name()).isFalse();
        }
    }
}
