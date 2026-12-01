package com.careerfit.global.auth;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 메모리 저장소. 서버를 재시작하면 모든 세션이 사라진다(모두 로그아웃된다).
 * 여러 요청이 동시에 접근하므로 ConcurrentHashMap을 쓴다.
 */
public class InMemoryLoginSessionRepository implements LoginSessionRepository {

    private final Map<String, LoginSession> sessionsByTokenHash = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @Override
    public LoginSession save(LoginSession session) {
        LoginSession saved = session.withId(sequence.incrementAndGet());
        // DB의 token_hash 유니크 제약과 같은 역할
        if (sessionsByTokenHash.putIfAbsent(saved.getTokenHash(), saved) != null) {
            throw new IllegalStateException("같은 토큰 해시의 세션이 이미 있습니다.");
        }
        return saved;
    }

    @Override
    public Optional<LoginSession> findByTokenHash(String tokenHash) {
        return Optional.ofNullable(sessionsByTokenHash.get(tokenHash));
    }

    @Override
    public void deleteByTokenHash(String tokenHash) {
        sessionsByTokenHash.remove(tokenHash);
    }

    @Override
    public int deleteExpired(LocalDateTime now) {
        int before = sessionsByTokenHash.size();
        sessionsByTokenHash.values().removeIf(session -> session.isExpired(now));
        return before - sessionsByTokenHash.size();
    }
}
