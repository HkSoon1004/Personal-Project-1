package com.careerfit.global.config;

/**
 * 서버가 뜰 때 만들 관리자 계정 (환경 변수 ADMIN_LOGIN_ID, ADMIN_PASSWORD).
 * 비밀번호가 로그에 찍히지 않도록 toString에서 가린다. (record의 기본 toString은 모든 값을 출력한다)
 */
public record AdminAccount(String loginId, String password) {

    @Override
    public String toString() {
        return "AdminAccount[loginId=" + loginId + ", password=****]";
    }
}
