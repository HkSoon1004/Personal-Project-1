package com.careerfit;

import com.careerfit.payment.gateway.PaymentGateway;
import com.careerfit.payment.gateway.PgApproval;

/**
 * 시연용 데이터(DemoData)의 결제를 위한 PG 감싸개.
 * 데모 회원의 결제는 토스에서 실제로 승인된 결제가 아니라서(결제 키가 가짜) 토스에 취소를 요청하면 항상 실패한다.
 * 그래서 결제 키가 데모용이면 토스를 부르지 않고 취소 성공으로 처리하고, 나머지는 실제 PG에 그대로 넘긴다.
 * DEMO_DATA가 켜져 있을 때만 Application이 이 감싸개를 쓴다.
 */
final class DemoPaymentGateway implements PaymentGateway {

    private final PaymentGateway delegate;

    DemoPaymentGateway(PaymentGateway delegate) {
        this.delegate = delegate;
    }

    @Override
    public PgApproval confirm(String paymentKey, String orderId, long amount) {
        return delegate.confirm(paymentKey, orderId, amount);
    }

    @Override
    public void cancel(String paymentKey, String reason, Long cancelAmount, String idempotencyKey) {
        if (DemoData.isDemoPaymentKey(paymentKey)) {
            return;
        }
        delegate.cancel(paymentKey, reason, cancelAmount, idempotencyKey);
    }
}
