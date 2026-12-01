package com.careerfit.global.auth;

import java.time.LocalDateTime;

/** 로그인 세션 (login_session 테이블). 토큰 원문이 아니라 해시만 가진다. */
public class LoginSession {

    private final Long id;
    private final long memberId;
    private final String tokenHash;
    private final LocalDateTime expiresAt;
    private final LocalDateTime createdAt;

    private LoginSession(Long id, long memberId, String tokenHash, LocalDateTime expiresAt, LocalDateTime createdAt) {
        this.id = id;
        this.memberId = memberId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    /** 새 세션. 유효 기간은 로그인 시점부터 고정이다 (사용할 때마다 연장하지 않는다). */
    public static LoginSession create(long memberId, String tokenHash, LocalDateTime now) {
        return new LoginSession(null, memberId, tokenHash, now.plus(SessionCookies.SESSION_DURATION), now);
    }

    /** 저장소가 id를 붙여 돌려줄 때 쓴다. */
    public LoginSession withId(long id) {
        return new LoginSession(id, memberId, tokenHash, expiresAt, createdAt);
    }

    /** 만료 시각과 같아지는 순간부터 만료로 본다. */
    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }

    public Long getId() {
        return id;
    }

    public long getMemberId() {
        return memberId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
