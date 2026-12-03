package com.careerfit.refund.controller;

import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;
import com.careerfit.global.validation.Inputs;
import com.careerfit.refund.service.AdminPaymentService;

/** 관리자 결제·환불 현황 (A-05). 관리자만 쓸 수 있다. */
public class AdminPaymentController {

    private final AdminPaymentService adminPaymentService;

    public AdminPaymentController(AdminPaymentService adminPaymentService) {
        this.adminPaymentService = adminPaymentService;
    }

    public void registerRoutes(Router router) {
        router.get("/api/admin/payments", Access.ADMIN, this::getPayments);
    }

    /** GET /api/admin/payments?cohortId=3 (cohortId를 빼면 모든 기수) */
    private Response getPayments(Request request) {
        return Response.ok(adminPaymentService.getPayments(parseCohortId(request.queryParam("cohortId"))));
    }

    private static Long parseCohortId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw Inputs.invalid("기수 번호가 올바르지 않습니다.");
        }
    }
}
