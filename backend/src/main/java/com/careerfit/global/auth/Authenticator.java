package com.careerfit.global.auth;

import java.util.Optional;

/** 세션 토큰(쿠키 값)으로 로그인 회원을 찾는다. 없거나 만료됐으면 빈 값이다. */
public interface Authenticator {

    Optional<LoginMember> authenticate(String sessionToken);
}
