package com.careerfit.cohort.controller;

import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.dto.CohortRequest;
import com.careerfit.cohort.dto.CohortStatusRequest;
import com.careerfit.cohort.service.AdminCohortService;
import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;
import com.careerfit.global.validation.Inputs;

/** /api/admin/cohorts : 관리자 기수 관리 (A-03). 관리자만 쓸 수 있다. */
public class AdminCohortController {

    private final AdminCohortService adminCohortService;

    public AdminCohortController(AdminCohortService adminCohortService) {
        this.adminCohortService = adminCohortService;
    }

    public void registerRoutes(Router router) {
        router.get("/api/admin/cohorts", Access.ADMIN, this::getCohorts);
        router.post("/api/admin/cohorts", Access.ADMIN, this::register);
        router.put("/api/admin/cohorts/{cohortId}", Access.ADMIN, this::update);
        router.patch("/api/admin/cohorts/{cohortId}/status", Access.ADMIN, this::changeStatus);
    }

    /** GET /api/admin/cohorts?courseId=1&status=RECRUITING (둘 다 빼도 된다) */
    private Response getCohorts(Request request) {
        return Response.ok(adminCohortService.getCohorts(
                parseCourseId(request.queryParam("courseId")), parseStatus(request.queryParam("status"))));
    }

    private Response register(Request request) {
        return Response.created(adminCohortService.register(request.bodyAs(CohortRequest.class)));
    }

    private Response update(Request request) {
        return Response.ok(adminCohortService.update(request.pathId("cohortId"), request.bodyAs(CohortRequest.class)));
    }

    private Response changeStatus(Request request) {
        CohortStatusRequest body = request.bodyAs(CohortStatusRequest.class);
        return Response.ok(adminCohortService.changeStatus(request.pathId("cohortId"), body.status()));
    }

    private static Long parseCourseId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw Inputs.invalid("과정 id는 숫자여야 합니다.");
        }
    }

    private static CohortStatus parseStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return CohortStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw Inputs.invalid("없는 기수 상태입니다.");
        }
    }
}
