package com.careerfit.global.error;

/**
 * 이 서비스의 모든 예상된 오류는 이 예외 하나로 던진다.
 * 공통 예외 처리기(ApiHttpHandler)가 { "code", "message" } 응답으로 바꾼다.
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.defaultMessage());
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }
}
