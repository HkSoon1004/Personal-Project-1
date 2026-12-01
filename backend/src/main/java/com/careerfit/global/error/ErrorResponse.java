package com.careerfit.global.error;

/** 에러 응답 본문: { "code": "LOGIN_FAILED", "message": "..." } */
public record ErrorResponse(String code, String message) {

    public static ErrorResponse from(BusinessException e) {
        return new ErrorResponse(e.errorCode().name(), e.getMessage());
    }
}
