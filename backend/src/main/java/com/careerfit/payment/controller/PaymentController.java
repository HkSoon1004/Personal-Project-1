package com.careerfit.payment.controller;

import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;
import com.careerfit.payment.dto.PaymentConfirmRequest;
import com.careerfit.payment.dto.PaymentPrepareRequest;
import com.careerfit.payment.service.PaymentService;

/** 결제 (U-08 결제, U-09 결제 결과). 로그인한 회원만 쓸 수 있다. */
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    public void registerRoutes(Router router) {
        router.get("/api/applications/{applicationId}/payment-quote", Access.USER, this::quote);
        router.post("/api/applications/{applicationId}/payments", Access.USER, this::prepare);
        router.post("/api/payments/confirm", Access.USER, this::confirm);
    }

    /** 결제 금액 미리 보기: GET /api/applications/{id}/payment-quote?couponCode=WELCOME10 (쿠폰 코드는 빼도 된다) */
    private Response quote(Request request) {
        long memberId = request.loginMember().memberId();
        return Response.ok(paymentService.quote(memberId, request.pathId("applicationId"),
                request.queryParam("couponCode")));
    }

    /** 결제 준비: 자리를 선점하고 결제창에 넘길 주문 번호·금액을 돌려준다. 본문 {"couponCode"}는 빼도 된다. */
    private Response prepare(Request request) {
        long memberId = request.loginMember().memberId();
        PaymentPrepareRequest body = request.hasBody()
                ? request.bodyAs(PaymentPrepareRequest.class) : PaymentPrepareRequest.NO_COUPON;
        return Response.created(paymentService.prepare(memberId, request.pathId("applicationId"), body));
    }

    /** 결제 승인: 결제창이 성공 주소로 돌려보낸 값으로 승인한다. */
    private Response confirm(Request request) {
        long memberId = request.loginMember().memberId();
        return Response.ok(paymentService.confirm(memberId, request.bodyAs(PaymentConfirmRequest.class)));
    }
}
