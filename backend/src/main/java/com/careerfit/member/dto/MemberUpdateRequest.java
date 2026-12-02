package com.careerfit.member.dto;

import com.careerfit.member.domain.MemberFields;

/**
 * 내 정보 수정 요청 (PATCH /api/me). 바꿀 수 있는 값은 이름·연락처·주소뿐이다.
 * 아이디·이메일·비밀번호는 받지 않는다 (본문에 있어도 무시된다).
 * 화면은 수정 폼의 값을 모두 보내므로 회원가입과 같은 규칙으로 모두 검사한다 (상세 주소만 선택).
 */
public record MemberUpdateRequest(
        String name,
        String phone,
        String zipCode,
        String address,
        String addressDetail
) {

    public MemberUpdateRequest {
        name = MemberFields.name(name);
        phone = MemberFields.phone(phone);
        zipCode = MemberFields.zipCode(zipCode);
        address = MemberFields.address(address);
        addressDetail = MemberFields.addressDetail(addressDetail);
    }
}
