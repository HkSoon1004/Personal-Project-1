package com.careerfit.member.controller;

import com.careerfit.global.auth.SessionCookies;
import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;
import com.careerfit.member.dto.AvailabilityResponse;
import com.careerfit.member.dto.LoginRequest;
import com.careerfit.member.dto.SignupRequest;
import com.careerfit.member.service.AuthService;
import com.careerfit.member.service.LoginResult;
import com.careerfit.member.service.MemberService;

/** /api/auth/** : 회원가입, 중복확인, 로그인, 로그아웃 */
public class AuthController {

    private final MemberService memberService;
    private final AuthService authService;
    private final SessionCookies sessionCookies;

    public AuthController(MemberService memberService, AuthService authService, SessionCookies sessionCookies) {
        this.memberService = memberService;
        this.authService = authService;
        this.sessionCookies = sessionCookies;
    }

    public void registerRoutes(Router router) {
        router.post("/api/auth/signup", Access.PUBLIC, this::signUp);
        router.get("/api/auth/check-login-id", Access.PUBLIC, this::checkLoginId);
        router.get("/api/auth/check-email", Access.PUBLIC, this::checkEmail);
        router.post("/api/auth/login", Access.PUBLIC, this::login);
        router.post("/api/auth/logout", Access.USER, this::logout);
    }

    private Response signUp(Request request) {
        return Response.created(memberService.signUp(request.bodyAs(SignupRequest.class)));
    }

    private Response checkLoginId(Request request) {
        return Response.ok(new AvailabilityResponse(memberService.isLoginIdAvailable(request.queryParam("loginId"))));
    }

    private Response checkEmail(Request request) {
        return Response.ok(new AvailabilityResponse(memberService.isEmailAvailable(request.queryParam("email"))));
    }

    private Response login(Request request) {
        LoginResult result = authService.login(request.bodyAs(LoginRequest.class));
        return Response.ok(result.member()).withCookie(sessionCookies.issue(result.sessionToken()));
    }

    private Response logout(Request request) {
        // Access.USER 경로라서 여기까지 왔다면 세션 쿠키가 있다.
        request.cookie(SessionCookies.NAME).ifPresent(authService::logout);
        return Response.noContent().withCookie(sessionCookies.expire());
    }
}
