package com.careerfit.refund.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** 환불 재시도 규칙 (FR-RFD-05): 실패 후 5분 간격, 자동으로 최대 3번, 그 뒤에는 관리자 처리. */
class RefundTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 10, 0);

    private static Refund failedAt(LocalDateTime time) {
        return Refund.request(1L, 1_000_000L, "회원 요청", NOW).withId(1L).fail(time);
    }

    @Test
    void 실패한_시각부터_5분이_지나야_자동_재시도_차례다() {
        Refund failed = failedAt(NOW);

        assertThat(failed.isAutoRetryDue(NOW.plusMinutes(5).minusSeconds(1))).isFalse();
        assertThat(failed.isAutoRetryDue(NOW.plusMinutes(5))).isTrue();
    }

    @Test
    void 다시_시도하면_요청_상태로_돌아가고_재시도_횟수가_늘어난다() {
        Refund retried = failedAt(NOW).retry(NOW.plusMinutes(5));

        assertThat(retried.getStatus()).isEqualTo(RefundStatus.REQUESTED);
        assertThat(retried.getRetryCount()).isEqualTo(1);
        assertThat(retried.getAmount()).isEqualTo(1_000_000L);
    }

    @Test
    void 자동_재시도를_3번_하고도_실패하면_더_자동으로_하지_않고_관리자_처리가_필요하다() {
        Refund refund = failedAt(NOW);
        LocalDateTime time = NOW;
        for (int i = 0; i < Refund.MAX_AUTO_RETRIES; i++) {
            assertThat(refund.needsManualAction()).isFalse();
            time = time.plus(Refund.RETRY_INTERVAL);
            refund = refund.retry(time).fail(time);
        }

        assertThat(refund.getRetryCount()).isEqualTo(3);
        assertThat(refund.needsManualAction()).isTrue();
        assertThat(refund.isAutoRetryDue(time.plusDays(1))).isFalse();
    }

    @Test
    void 요청_중이거나_실패한_환불은_처리_중이고_완료된_환불은_아니다() {
        Refund requested = Refund.request(1L, 1_000_000L, "회원 요청", NOW).withId(1L);

        assertThat(requested.isInProgress()).isTrue();
        assertThat(requested.fail(NOW).isInProgress()).isTrue();
        assertThat(requested.complete(NOW).isInProgress()).isFalse();
    }

    @Test
    void 실패한_환불만_다시_시도할_수_있다() {
        Refund requested = Refund.request(1L, 1_000_000L, "회원 요청", NOW).withId(1L);

        assertThatThrownBy(() -> requested.retry(NOW)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> requested.complete(NOW).retry(NOW)).isInstanceOf(IllegalStateException.class);
    }
}
