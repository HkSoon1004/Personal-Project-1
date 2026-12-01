package com.careerfit.member.dto;

import com.careerfit.member.domain.Member;

/** 회원 정보 응답. 비밀번호 해시는 절대 내보내지 않는다. */
public record MemberResponse(
        long id,
        String loginId,
        String email,
        String name,
        String phone,
        String zipCode,
        String address,
        String addressDetail,
        String role
) {

    public static MemberResponse from(Member member) {
        return new MemberResponse(
                member.getId(),
                member.getLoginId(),
                member.getEmail(),
                member.getName(),
                member.getPhone(),
                member.getZipCode(),
                member.getAddress(),
                member.getAddressDetail(),
                member.getRole().name()
        );
    }
}
