package com.careerfit.payment.gateway;

/**
 * PG 키(TOSS_SECRET_KEY)가 설정되지 않았을 때 쓰는 구현. 호출하면 항상 실패한다.
 * 키가 없어도 서버는 뜨고(결제 외 기능은 동작), 결제를 시도할 때 원인을 알 수 있게 한다.
 */
public class UnavailablePaymentGateway implements PaymentGateway {

    private static final String MESSAGE = "결제 설정이 되어 있지 않습니다. 관리자에게 문의해 주세요.";

    @Override
    public PgApproval confirm(String paymentKey, String orderId, long amount) {
        throw new PaymentGatewayException("NOT_CONFIGURED", MESSAGE, false);
    }

    @Override
    public void cancel(String paymentKey, String reason, Long cancelAmount, String idempotencyKey) {
        throw new PaymentGatewayException("NOT_CONFIGURED", MESSAGE, false);
    }
}
