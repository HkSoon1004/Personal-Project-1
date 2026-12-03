package com.careerfit.refund.controller;

import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;
import com.careerfit.refund.dto.RefundRequest;
import com.careerfit.refund.service.RefundService;

/** 결제·환불 내역과 환불 요청 (U-07 마이페이지). 로그인한 회원만 쓸 수 있다. */
public class RefundController {

    private final RefundService refundService;

    public RefundController(RefundService refundService) {
        this.refundService = refundService;
    }

    public void registerRoutes(Router router) {
        router.get("/api/me/payments", Access.USER, this::getMyPayments);
        router.post("/api/payments/{paymentId}/refunds", Access.USER, this::refund);
    }

    private Response getMyPayments(Request request) {
        return Response.ok(refundService.getMyPayments(request.loginMember().memberId()));
    }

    /** 본문은 { "reason": "..." } 또는 빈 객체 {} (사유를 비우면 "회원 요청") */
    private Response refund(Request request) {
        long memberId = request.loginMember().memberId();
        RefundRequest body = request.bodyAs(RefundRequest.class);
        return Response.ok(refundService.refund(memberId, request.pathId("paymentId"), body));
    }
}
