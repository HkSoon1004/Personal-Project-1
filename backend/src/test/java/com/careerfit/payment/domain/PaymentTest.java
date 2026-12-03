package com.careerfit.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class PaymentTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);

    @Test
    void 결제_준비는_READY이고_자리를_10분_동안_잡는다() {
        Payment payment = Payment.ready(1L, "CF-order", 1_000_000L, NOW);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.READY);
        assertThat(payment.getReservedUntil()).isEqualTo(NOW.plusMinutes(10));
        assertThat(payment.getPaymentKey()).isNull();
    }

    @Test
    void 금액이_0원_이하면_결제를_만들_수_없다() {
        assertThatThrownBy(() -> Payment.ready(1L, "CF-order", 0L, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 선점은_만료_시각_정각부터_끝난_것으로_본다() {
        Payment payment = Payment.ready(1L, "CF-order", 1_000_000L, NOW);

        assertThat(payment.isReservationExpired(NOW.plusMinutes(10).minusSeconds(1))).isFalse();
        assertThat(payment.isReservationExpired(NOW.plusMinutes(10))).isTrue();
    }

    @Test
    void 승인하면_결제_키와_수단이_기록된다() {
        Payment done = Payment.ready(1L, "CF-order", 1_000_000L, NOW)
                .approve("pay-key", "카드", NOW.plusMinutes(1), NOW.plusMinutes(1));

        assertThat(done.getStatus()).isEqualTo(PaymentStatus.DONE);
        assertThat(done.getPaymentKey()).isEqualTo("pay-key");
        assertThat(done.getMethod()).isEqualTo("카드");
        assertThat(done.getApprovedAt()).isEqualTo(NOW.plusMinutes(1));
    }

    @Test
    void READY가_아닌_결제는_승인_실패_만료로_바꿀_수_없다() {
        Payment done = Payment.ready(1L, "CF-order", 1_000_000L, NOW).approve("pay-key", "카드", NOW, NOW);
        Payment expired = Payment.ready(1L, "CF-order2", 1_000_000L, NOW).expire(NOW);

        assertThatThrownBy(() -> done.approve("pay-key", "카드", NOW, NOW)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> done.expire(NOW)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> expired.fail("이유", NOW)).isInstanceOf(IllegalStateException.class);
    }
}
