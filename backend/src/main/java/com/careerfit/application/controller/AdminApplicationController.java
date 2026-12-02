package com.careerfit.application.controller;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.dto.ReviewRequest;
import com.careerfit.application.service.AdminApplicationService;
import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;
import com.careerfit.global.validation.Inputs;

/** 관리자 지원자 심사 (A-04). 관리자만 쓸 수 있다. */
public class AdminApplicationController {

    private final AdminApplicationService adminApplicationService;

    public AdminApplicationController(AdminApplicationService adminApplicationService) {
        this.adminApplicationService = adminApplicationService;
    }

    public void registerRoutes(Router router) {
        router.get("/api/admin/cohorts/{cohortId}/applications", Access.ADMIN, this::getApplications);
        router.patch("/api/admin/applications/{applicationId}/review", Access.ADMIN, this::review);
    }

    /** GET /api/admin/cohorts/{cohortId}/applications?status=SUBMITTED (status를 빼면 전체) */
    private Response getApplications(Request request) {
        return Response.ok(adminApplicationService.getApplications(
                request.pathId("cohortId"), parseStatus(request.queryParam("status"))));
    }

    private Response review(Request request) {
        ReviewRequest body = request.bodyAs(ReviewRequest.class);
        return Response.ok(adminApplicationService.review(request.pathId("applicationId"), body.result()));
    }

    private static ApplicationStatus parseStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return ApplicationStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw Inputs.invalid("없는 지원서 상태입니다.");
        }
    }
}
