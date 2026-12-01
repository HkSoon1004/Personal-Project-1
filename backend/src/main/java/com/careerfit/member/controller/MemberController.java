package com.careerfit.member.controller;

import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;
import com.careerfit.member.service.MemberService;

/** /api/me : 내 정보. 프론트는 이 API로 로그인 상태를 확인한다 (200이면 로그인, 401이면 비로그인). */
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    public void registerRoutes(Router router) {
        router.get("/api/me", Access.USER, this::getMe);
    }

    private Response getMe(Request request) {
        return Response.ok(memberService.getMember(request.loginMember().memberId()));
    }
}
