package com.careerfit.member.service;

import com.careerfit.global.auth.PasswordHasher;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.member.domain.Member;
import com.careerfit.member.domain.MemberFields;
import com.careerfit.member.dto.MemberResponse;
import com.careerfit.member.dto.SignupRequest;
import com.careerfit.member.repository.MemberRepository;
import java.time.Clock;
import java.time.LocalDateTime;

/** 회원가입, 중복확인, 내 정보 조회 */
public class MemberService {

    private final MemberRepository memberRepository;
    private final PasswordHasher passwordHasher;
    private final Clock clock;

    public MemberService(MemberRepository memberRepository, PasswordHasher passwordHasher, Clock clock) {
        this.memberRepository = memberRepository;
        this.passwordHasher = passwordHasher;
        this.clock = clock;
    }

    public MemberResponse signUp(SignupRequest request) {
        // 중복확인을 거쳤더라도 그사이 다른 사람이 가입했을 수 있으므로 가입 시점에 다시 확인한다.
        // 동시에 같은 아이디로 가입하는 경우는 저장소의 save가 마지막으로 막는다.
        if (memberRepository.existsByLoginId(request.loginId())) {
            throw new BusinessException(ErrorCode.DUPLICATE_LOGIN_ID);
        }
        if (memberRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        Member member = Member.signUp(
                request.loginId(),
                request.email(),
                passwordHasher.hash(request.password()),
                request.name(),
                request.phone(),
                request.zipCode(),
                request.address(),
                request.addressDetail(),
                LocalDateTime.now(clock)
        );
        return MemberResponse.from(memberRepository.save(member));
    }

    public boolean isLoginIdAvailable(String loginId) {
        return !memberRepository.existsByLoginId(MemberFields.loginId(loginId));
    }

    public boolean isEmailAvailable(String email) {
        return !memberRepository.existsByEmail(MemberFields.email(email));
    }

    public MemberResponse getMember(long memberId) {
        return memberRepository.findById(memberId)
                .map(MemberResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }
}
