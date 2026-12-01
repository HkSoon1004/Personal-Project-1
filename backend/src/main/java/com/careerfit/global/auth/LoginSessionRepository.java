package com.careerfit.global.auth;

import java.time.LocalDateTime;
import java.util.Optional;

/** 로그인 세션 저장소. 지금은 메모리 구현을 쓰고, DB를 붙일 때 JDBC 구현으로 바꾼다. */
public interface LoginSessionRepository {

    LoginSession save(LoginSession session);

    Optional<LoginSession> findByTokenHash(String tokenHash);

    void deleteByTokenHash(String tokenHash);

    /** 만료된 세션을 지우고 지운 개수를 돌려준다. */
    int deleteExpired(LocalDateTime now);
}
