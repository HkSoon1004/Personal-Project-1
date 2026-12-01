package com.careerfit.global.auth;

import java.time.Duration;

/**
 * 세션 쿠키(Set-Cookie 헤더 값)를 만든다.
 * - HttpOnly: 자바스크립트가 쿠키를 읽지 못해 XSS로 세션을 훔치기 어렵다.
 * - SameSite=Lax: 다른 사이트에서 보낸 POST 요청에는 쿠키가 붙지 않아 CSRF를 막는다.
 * - Secure: HTTPS에서만 쿠키를 보낸다. 로컬(http)에서는 끄고 운영에서 켠다.
 */
public class SessionCookies {

    public static final String NAME = "SESSION";
    public static final Duration SESSION_DURATION = Duration.ofDays(7);

    private final boolean secure;

    public SessionCookies(boolean secure) {
        this.secure = secure;
    }

    public String issue(String token) {
        return build(token, SESSION_DURATION.toSeconds());
    }

    /** 로그아웃 시 브라우저의 쿠키를 지운다 (Max-Age=0). */
    public String expire() {
        return build("", 0);
    }

    private String build(String value, long maxAgeSeconds) {
        String cookie = NAME + "=" + value + "; Path=/; Max-Age=" + maxAgeSeconds + "; HttpOnly; SameSite=Lax";
        return secure ? cookie + "; Secure" : cookie;
    }
}
