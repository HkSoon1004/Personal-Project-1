package com.careerfit.application.controller;

import com.careerfit.application.dto.ApplicationRequest;
import com.careerfit.application.service.ApplicationService;
import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;

/** 회원의 지원서 (U-05 지원서 작성, U-06 지원 완료, U-07 마이페이지). 로그인한 회원만 쓸 수 있다. */
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    public void registerRoutes(Router router) {
        router.post("/api/cohorts/{cohortId}/applications", Access.USER, this::submit);
        router.get("/api/me/applications", Access.USER, this::getMyApplications);
        router.get("/api/applications/{applicationId}", Access.USER, this::getMyApplication);
        router.delete("/api/applications/{applicationId}", Access.USER, this::cancel);
    }

    private Response submit(Request request) {
        ApplicationRequest body = request.bodyAs(ApplicationRequest.class);
        return Response.created(applicationService.submit(memberId(request), request.pathId("cohortId"), body));
    }

    private Response getMyApplications(Request request) {
        return Response.ok(applicationService.getMyApplications(memberId(request)));
    }

    private Response getMyApplication(Request request) {
        return Response.ok(applicationService.getMyApplication(memberId(request), request.pathId("applicationId")));
    }

    /** 지원서를 지우지 않고 취소(CANCELED) 상태로 바꾼다. 바뀐 지원서를 돌려준다. */
    private Response cancel(Request request) {
        return Response.ok(applicationService.cancel(memberId(request), request.pathId("applicationId")));
    }

    private static long memberId(Request request) {
        return request.loginMember().memberId();
    }
}
