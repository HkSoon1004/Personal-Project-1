package com.careerfit.global.auth;

/** 세션으로 확인된 현재 로그인 회원. 컨트롤러는 이 값으로 "누가 요청했는지"를 안다. */
public record LoginMember(long memberId, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
