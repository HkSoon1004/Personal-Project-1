package com.careerfit.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.global.auth.BcryptPasswordHasher;
import com.careerfit.global.auth.PasswordHasher;
import com.careerfit.global.auth.Role;
import com.careerfit.global.config.AdminAccount;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.global.time.Clocks;
import com.careerfit.member.domain.Member;
import com.careerfit.member.repository.InMemoryMemberRepository;
import com.careerfit.member.repository.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 서버 시작 시 환경 변수로 만드는 관리자 계정 */
class AdminAccountTest {

    private MemberRepository memberRepository;
    private PasswordHasher passwordHasher;
    private MemberService memberService;

    @BeforeEach
    void setUp() {
        memberRepository = new InMemoryMemberRepository();
        passwordHasher = new BcryptPasswordHasher(4);
        memberService = new MemberService(memberRepository, passwordHasher, Clocks.seoul());
    }

    @Test
    void 관리자_권한으로_만들고_비밀번호는_해시로만_저장한다() {
        boolean created = memberService.createAdminIfAbsent("admin", "admin1234");

        assertThat(created).isTrue();
        Member admin = memberRepository.findByLoginId("admin").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.getPasswordHash()).isNotEqualTo("admin1234");
        assertThat(passwordHasher.matches("admin1234", admin.getPasswordHash())).isTrue();
    }

    @Test
    void 같은_아이디가_이미_있으면_다시_만들지_않는다() {
        memberService.createAdminIfAbsent("admin", "admin1234");

        assertThat(memberService.createAdminIfAbsent("admin", "other5678")).isFalse();
        Member admin = memberRepository.findByLoginId("admin").orElseThrow();
        assertThat(passwordHasher.matches("admin1234", admin.getPasswordHash())).isTrue();
    }

    @Test
    void 회원가입_규칙에_맞지_않는_비밀번호는_거부한다() {
        assertThatThrownBy(() -> memberService.createAdminIfAbsent("admin", "admin"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void 설정을_로그에_찍어도_비밀번호는_보이지_않는다() {
        assertThat(new AdminAccount("admin", "admin1234").toString()).doesNotContain("admin1234");
    }
}
