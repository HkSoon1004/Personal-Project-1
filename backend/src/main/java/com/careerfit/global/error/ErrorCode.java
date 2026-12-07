package com.careerfit.global.error;

/**
 * 에러 코드 목록. HTTP 상태 코드와 기본 메시지를 함께 가진다.
 * 목록은 docs/REQUIREMENTS.md 9.1을 따르고, 기능을 만들 때 필요한 코드를 추가한다.
 */
public enum ErrorCode {

    INVALID_INPUT(400, "입력값을 확인해 주세요."),
    UNAUTHORIZED(401, "로그인이 필요합니다."),
    LOGIN_FAILED(401, "아이디 또는 비밀번호가 올바르지 않습니다."),
    FORBIDDEN(403, "권한이 없습니다."),
    NOT_FOUND(404, "요청한 대상을 찾을 수 없습니다."),
    DUPLICATE_LOGIN_ID(409, "이미 사용 중인 아이디입니다."),
    DUPLICATE_EMAIL(409, "이미 가입된 이메일입니다."),
    DUPLICATE_COHORT_GENERATION(409, "이 과정에 이미 같은 기수 번호가 있습니다."),
    INVALID_COHORT_STATUS(400, "바꿀 수 없는 기수 상태입니다."),
    COHORT_NOT_RECRUITING(400, "모집 중인 기수가 아닙니다."),
    COHORT_CANCELED(409, "폐강된 기수입니다."),
    DUPLICATE_APPLICATION(409, "이미 지원한 기수입니다."),
    INVALID_APPLICATION_STATUS(400, "지금 상태에서는 할 수 없는 요청입니다."),
    PAYMENT_DEADLINE_PASSED(400, "결제 기한이 지났습니다."),
    COHORT_FULL(409, "남은 자리가 없습니다."),
    PAYMENT_AMOUNT_MISMATCH(400, "결제 금액이 올바르지 않습니다."),
    PAYMENT_ALREADY_PROCESSED(409, "이미 처리된 결제입니다."),
    PAYMENT_RESERVATION_EXPIRED(400, "결제 시간(10분)이 지나 자리가 풀렸습니다. 다시 결제해 주세요."),
    PAYMENT_FAILED(400, "결제를 완료하지 못했습니다."),
    REFUND_NOT_ALLOWED(400, "환불할 수 있는 기간이 지났습니다."),
    REFUND_IN_PROGRESS(409, "이미 처리 중인 환불이 있습니다."),
    COUPON_NOT_AVAILABLE(400, "사용할 수 없는 쿠폰입니다."),
    DUPLICATE_COUPON_CODE(409, "이미 있는 쿠폰 코드입니다."),
    INTERNAL_ERROR(500, "서버 내부 오류가 발생했습니다.");

    private final int status;
    private final String defaultMessage;

    ErrorCode(int status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public int status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
