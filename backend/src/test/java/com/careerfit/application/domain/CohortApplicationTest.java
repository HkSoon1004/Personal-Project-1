package com.careerfit.application.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CohortApplicationTest {

    private static final LocalDateTime APPLIED_AT = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 15, 30);

    private final CohortApplication submitted = CohortApplication.submit(1L, 10L,
            new ApplicationAnswers("백엔드 개발자가 되고 싶습니다.", null, ApplicationChannel.SEARCH), APPLIED_AT)
            .withId(100L);

    @Test
    void 제출하면_심사중이고_결제_기한과_심사_시각은_없다() {
        assertThat(submitted.getStatus()).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(submitted.getCreatedAt()).isEqualTo(APPLIED_AT);
        assertThat(submitted.getPaymentDueAt()).isNull();
        assertThat(submitted.getReviewedAt()).isNull();
    }

    @Test
    void 심사중이면_취소할_수_있다() {
        CohortApplication canceled = submitted.cancel(NOW);

        assertThat(canceled.getStatus()).isEqualTo(ApplicationStatus.CANCELED);
        assertThat(canceled.getId()).isEqualTo(100L);
        assertThat(canceled.getUpdatedAt()).isEqualTo(NOW);
        assertThat(submitted.getStatus()).as("원래 객체는 바뀌지 않는다").isEqualTo(ApplicationStatus.SUBMITTED);
    }

    @Test
    void 합격하면_결제_기한이_정확히_72시간_뒤로_정해진다() {
        CohortApplication accepted = submitted.accept(NOW);

        assertThat(accepted.getStatus()).isEqualTo(ApplicationStatus.ACCEPTED);
        assertThat(accepted.getPaymentDueAt()).isEqualTo(LocalDateTime.of(2026, 12, 6, 15, 30));
        assertThat(accepted.getReviewedAt()).isEqualTo(NOW);
    }

    @Test
    void 불합격하면_심사_시각만_남고_결제_기한은_없다() {
        CohortApplication rejected = submitted.reject(NOW);

        assertThat(rejected.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
        assertThat(rejected.getReviewedAt()).isEqualTo(NOW);
        assertThat(rejected.getPaymentDueAt()).isNull();
    }

    @Test
    void 합격한_뒤에는_취소할_수_없다() {
        CohortApplication accepted = submitted.accept(NOW);

        assertInvalidStatus(() -> accepted.cancel(NOW));
    }

    @Test
    void 이미_심사한_지원서는_다시_심사할_수_없다() {
        CohortApplication accepted = submitted.accept(NOW);
        CohortApplication rejected = submitted.reject(NOW);

        assertInvalidStatus(() -> accepted.accept(NOW));
        assertInvalidStatus(() -> accepted.reject(NOW));
        assertInvalidStatus(() -> rejected.accept(NOW));
    }

    @Test
    void 취소한_지원서는_합격시키거나_다시_취소할_수_없다() {
        CohortApplication canceled = submitted.cancel(NOW);

        assertInvalidStatus(() -> canceled.accept(NOW));
        assertInvalidStatus(() -> canceled.cancel(NOW));
    }

    @Test
    void 본인_지원서인지_확인한다() {
        assertThat(submitted.isOwnedBy(1L)).isTrue();
        assertThat(submitted.isOwnedBy(2L)).isFalse();
    }

    private static void assertInvalidStatus(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.INVALID_APPLICATION_STATUS);
    }
}
