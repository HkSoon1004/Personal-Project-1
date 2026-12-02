package com.careerfit.member.service;

import com.careerfit.global.auth.PasswordHasher;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.member.domain.Member;
import com.careerfit.member.domain.MemberFields;
import com.careerfit.member.dto.MemberResponse;
import com.careerfit.member.dto.MemberUpdateRequest;
import com.careerfit.member.dto.SignupRequest;
import com.careerfit.member.repository.MemberRepository;
import java.time.Clock;
import java.time.LocalDateTime;

/** 회원가입, 중복확인, 내 정보 조회·수정 */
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

    /**
     * 관리자 계정이 없으면 만든다. 이미 같은 아이디가 있으면 아무것도 하지 않고 false를 돌려준다.
     * (지금은 메모리 저장소라 서버를 켤 때마다 새로 만들지만, DB를 붙이면 처음 한 번만 만들어진다)
     * 아이디·비밀번호는 회원가입과 같은 규칙으로 검사하고, 규칙에 맞지 않으면 INVALID_INPUT을 던져 서버 시작을 멈춘다.
     */
    public boolean createAdminIfAbsent(String loginId, String password) {
        String validLoginId = MemberFields.loginId(loginId);
        String validPassword = MemberFields.password(password);
        if (memberRepository.existsByLoginId(validLoginId)) {
            return false;
        }
        memberRepository.save(Member.admin(validLoginId, passwordHasher.hash(validPassword), LocalDateTime.now(clock)));
        return true;
    }

    public boolean isLoginIdAvailable(String loginId) {
        return !memberRepository.existsByLoginId(MemberFields.loginId(loginId));
    }

    public boolean isEmailAvailable(String email) {
        return !memberRepository.existsByEmail(MemberFields.email(email));
    }

    public MemberResponse getMember(long memberId) {
        return MemberResponse.from(findMember(memberId));
    }

    /** 내 정보 수정 (FR-MEM-04). 이름·연락처·주소만 바꿀 수 있다. */
    public MemberResponse updateMember(long memberId, MemberUpdateRequest request) {
        Member changed = findMember(memberId).changeProfile(
                request.name(),
                request.phone(),
                request.zipCode(),
                request.address(),
                request.addressDetail(),
                LocalDateTime.now(clock)
        );
        return MemberResponse.from(memberRepository.update(changed));
    }

    private Member findMember(long memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }
}
