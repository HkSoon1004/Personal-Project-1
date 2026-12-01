package com.careerfit.member.service;

import com.careerfit.global.auth.Authenticator;
import com.careerfit.global.auth.LoginMember;
import com.careerfit.global.auth.LoginSession;
import com.careerfit.global.auth.LoginSessionRepository;
import com.careerfit.global.auth.PasswordHasher;
import com.careerfit.global.auth.SessionTokens;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.member.domain.Member;
import com.careerfit.member.dto.LoginRequest;
import com.careerfit.member.dto.MemberResponse;
import com.careerfit.member.repository.MemberRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 로그인·로그아웃과 세션 확인.
 * 흐름: 비밀번호 확인 → 무작위 토큰 생성 → 토큰의 해시만 저장 → 토큰 원문은 쿠키로 응답
 */
public class AuthService implements Authenticator {

    private final MemberRepository memberRepository;
    private final LoginSessionRepository sessionRepository;
    private final PasswordHasher passwordHasher;
    private final Clock clock;

    public AuthService(MemberRepository memberRepository, LoginSessionRepository sessionRepository,
                       PasswordHasher passwordHasher, Clock clock) {
        this.memberRepository = memberRepository;
        this.sessionRepository = sessionRepository;
        this.passwordHasher = passwordHasher;
        this.clock = clock;
    }

    public LoginResult login(LoginRequest request) {
        // 아이디가 없는 경우와 비밀번호가 틀린 경우를 같은 에러로 응답한다.
        // 다르게 응답하면 어떤 아이디가 가입돼 있는지 알아낼 수 있기 때문이다.
        Member member = memberRepository.findByLoginId(request.loginId())
                .filter(found -> passwordHasher.matches(request.password(), found.getPasswordHash()))
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED));

        String token = SessionTokens.generate();
        sessionRepository.save(LoginSession.create(member.getId(), SessionTokens.hash(token), LocalDateTime.now(clock)));
        return new LoginResult(token, MemberResponse.from(member));
    }

    public void logout(String sessionToken) {
        sessionRepository.deleteByTokenHash(SessionTokens.hash(sessionToken));
    }

    @Override
    public Optional<LoginMember> authenticate(String sessionToken) {
        String tokenHash = SessionTokens.hash(sessionToken);
        Optional<LoginSession> session = sessionRepository.findByTokenHash(tokenHash);
        if (session.isEmpty()) {
            return Optional.empty();
        }
        if (session.get().isExpired(LocalDateTime.now(clock))) {
            sessionRepository.deleteByTokenHash(tokenHash);
            return Optional.empty();
        }
        return memberRepository.findById(session.get().getMemberId())
                .map(member -> new LoginMember(member.getId(), member.getRole()));
    }

    /** 스케줄러가 주기적으로 부른다. */
    public int deleteExpiredSessions() {
        return sessionRepository.deleteExpired(LocalDateTime.now(clock));
    }
}
