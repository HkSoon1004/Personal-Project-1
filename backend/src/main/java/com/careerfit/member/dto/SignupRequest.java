package com.careerfit.member.dto;

import com.careerfit.member.domain.MemberFields;

/**
 * 회원가입 요청. 생성자에서 입력값을 검사하고 저장할 형태로 정리한다.
 * 이 객체가 만들어졌다면 모든 값이 규칙에 맞는 상태다.
 */
public record SignupRequest(
        String loginId,
        String password,
        String email,
        String name,
        String phone,
        String zipCode,
        String address,
        String addressDetail
) {

    public SignupRequest {
        loginId = MemberFields.loginId(loginId);
        password = MemberFields.password(password);
        email = MemberFields.email(email);
        name = MemberFields.name(name);
        phone = MemberFields.phone(phone);
        zipCode = MemberFields.zipCode(zipCode);
        address = MemberFields.address(address);
        addressDetail = MemberFields.addressDetail(addressDetail);
    }

    /** 실수로 로그에 찍혀도 비밀번호가 보이지 않게 한다. */
    @Override
    public String toString() {
        return "SignupRequest[loginId=" + loginId + "]";
    }
}
