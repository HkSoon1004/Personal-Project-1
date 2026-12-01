package com.careerfit.member.dto;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;

/**
 * 로그인 요청. 형식 검사는 하지 않고 빈 값만 막는다.
 * (형식이 틀린 아이디도 "아이디 또는 비밀번호 불일치"로 똑같이 응답하기 위해서다)
 */
public record LoginRequest(String loginId, String password) {

    public LoginRequest {
        if (loginId == null || loginId.isBlank() || password == null || password.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "아이디와 비밀번호를 입력해 주세요.");
        }
        loginId = loginId.trim();
    }

    @Override
    public String toString() {
        return "LoginRequest[loginId=" + loginId + "]";
    }
}
