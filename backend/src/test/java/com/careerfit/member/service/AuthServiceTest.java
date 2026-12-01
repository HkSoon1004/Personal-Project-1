package com.careerfit.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.global.auth.BcryptPasswordHasher;
import com.careerfit.global.auth.InMemoryLoginSessionRepository;
import com.careerfit.global.auth.LoginSessionRepository;
import com.careerfit.global.auth.PasswordHasher;
import com.careerfit.global.auth.Role;
import com.careerfit.global.auth.SessionTokens;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.global.time.Clocks;
import com.careerfit.member.dto.LoginRequest;
import com.careerfit.member.dto.SignupRequest;
import com.careerfit.member.repository.InMemoryMemberRepository;
import com.careerfit.member.repository.MemberRepository;
import com.careerfit.support.MutableClock;
import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthServiceTest {

    private MutableClock clock;
    private LoginSessionRepository sessionRepository;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(LocalDateTime.of(2026, 12, 1, 10, 0), Clocks.SEOUL);
        MemberRepository memberRepository = new InMemoryMemberRepository();
        sessionRepository = new InMemoryLoginSessionRepository();
        PasswordHasher passwordHasher = new BcryptPasswordHasher(4);
        authService = new AuthService(memberRepository, sessionRepository, passwordHasher, clock);

        new MemberService(memberRepository, passwordHasher, clock).signUp(new SignupRequest(
                "user01", "password1", "user01@example.com", "홍길동", "010-1234-5678", "06236", "서울시 강남구", null));
    }

    @Test
    void 로그인하면_토큰_원문이_아니라_해시만_저장한다() {
        LoginResult result = authService.login(new LoginRequest("user01", "password1"));

        assertThat(sessionRepository.findByTokenHash(result.sessionToken())).isEmpty();
        assertThat(sessionRepository.findByTokenHash(SessionTokens.hash(result.sessionToken()))).isPresent();
    }

    @Test
    void 로그인한_토큰으로_회원을_찾는다() {
        LoginResult result = authService.login(new LoginRequest("user01", "password1"));

        assertThat(authService.authenticate(result.sessionToken()))
                .hasValueSatisfying(member -> {
                    assertThat(member.memberId()).isEqualTo(result.member().id());
                    assertThat(member.role()).isEqualTo(Role.USER);
                });
    }

    @Test
    void 비밀번호가_틀리면_LOGIN_FAILED() {
        assertLoginFailed(new LoginRequest("user01", "wrongpass1"));
    }

    @Test
    void 없는_아이디도_같은_LOGIN_FAILED() {
        assertLoginFailed(new LoginRequest("nobody", "password1"));
    }

    @Test
    void 세션은_7일이_되기_직전까지_유효하다() {
        String token = authService.login(new LoginRequest("user01", "password1")).sessionToken();

        clock.advance(Duration.ofDays(7).minusSeconds(1));

        assertThat(authService.authenticate(token)).isPresent();
    }

    @Test
    void 세션은_정확히_7일이_되면_만료되고_저장소에서_지워진다() {
        String token = authService.login(new LoginRequest("user01", "password1")).sessionToken();

        clock.advance(Duration.ofDays(7));

        assertThat(authService.authenticate(token)).isEmpty();
        assertThat(sessionRepository.findByTokenHash(SessionTokens.hash(token))).isEmpty();
    }

    @Test
    void 만료_세션_정리는_만료된_세션만_지운다() {
        authService.login(new LoginRequest("user01", "password1"));
        clock.advance(Duration.ofDays(3));
        String laterToken = authService.login(new LoginRequest("user01", "password1")).sessionToken();

        clock.advance(Duration.ofDays(4)); // 첫 세션은 7일, 두 번째 세션은 4일 지남

        assertThat(authService.deleteExpiredSessions()).isEqualTo(1);
        assertThat(authService.authenticate(laterToken)).isPresent();
    }

    @Test
    void 로그아웃하면_그_토큰은_더_이상_쓸_수_없다() {
        String token = authService.login(new LoginRequest("user01", "password1")).sessionToken();

        authService.logout(token);

        assertThat(authService.authenticate(token)).isEmpty();
    }

    @Test
    void 존재하지_않는_토큰은_비로그인이다() {
        assertThat(authService.authenticate("made-up-token")).isEmpty();
    }

    private void assertLoginFailed(LoginRequest request) {
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.LOGIN_FAILED);
    }
}
