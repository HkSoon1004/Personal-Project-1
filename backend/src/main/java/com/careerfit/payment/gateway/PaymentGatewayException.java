package com.careerfit.payment.gateway;

/**
 * PG 호출 실패.
 *
 * uncertain이 true면 응답을 받지 못해(연결 실패, 시간 초과) PG 쪽에서 결제가 됐는지 알 수 없다는 뜻이다.
 * 이때는 혹시 승인됐을 수 있으므로 서비스가 취소를 한 번 더 요청해 안전하게 정리한다.
 */
public class PaymentGatewayException extends RuntimeException {

    private final String code;
    private final boolean uncertain;

    public PaymentGatewayException(String code, String message, boolean uncertain) {
        super(message);
        this.code = code;
        this.uncertain = uncertain;
    }

    public PaymentGatewayException(String code, String message, boolean uncertain, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.uncertain = uncertain;
    }

    /** PG의 오류 코드 (예: 토스의 "REJECT_CARD_COMPANY"). 응답이 없으면 우리가 정한 코드 */
    public String code() {
        return code;
    }

    public boolean uncertain() {
        return uncertain;
    }
}
