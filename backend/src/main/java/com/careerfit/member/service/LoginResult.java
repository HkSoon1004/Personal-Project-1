package com.careerfit.member.service;

import com.careerfit.member.dto.MemberResponse;

/**
 * 로그인 결과. sessionToken은 컨트롤러가 쿠키로만 내보내고 응답 본문에는 넣지 않는다.
 */
public record LoginResult(String sessionToken, MemberResponse member) {

    @Override
    public String toString() {
        return "LoginResult[memberId=" + member.id() + "]";
    }
}
