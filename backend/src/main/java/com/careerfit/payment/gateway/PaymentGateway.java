package com.careerfit.payment.gateway;

/**
 * PG사(결제 대행사) 호출을 감싼 인터페이스.
 * 실제 구현은 토스페이먼츠(TossPaymentGateway)이고, 테스트에서는 가짜 구현을 쓴다 (conventions.md 5장).
 * 서비스는 이 인터페이스만 알기 때문에 PG사를 바꿔도 서비스 코드는 그대로다.
 */
public interface PaymentGateway {

    /**
     * 결제 승인. 결제창에서 사용자가 인증을 마친 결제를 실제로 확정한다.
     *
     * @throws PaymentGatewayException PG가 거절했거나 응답을 받지 못했을 때
     */
    PgApproval confirm(String paymentKey, String orderId, long amount);

    /**
     * 결제 취소 (보상 처리, 환불).
     *
     * @param cancelAmount   취소할 금액. null이면 전액 취소
     * @param idempotencyKey 멱등 키. 같은 키로 다시 보낸 요청은 PG가 한 번만 처리하고 처음 결과를 돌려준다.
     *                       응답을 못 받아 다시 시도할 때 두 번 취소(이중 환불)되지 않게 한다. 환불 하나마다 고정된 값을 쓴다
     * @throws PaymentGatewayException PG가 거절했거나 응답을 받지 못했을 때
     */
    void cancel(String paymentKey, String reason, Long cancelAmount, String idempotencyKey);
}
