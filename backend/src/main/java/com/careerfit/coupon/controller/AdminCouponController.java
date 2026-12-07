package com.careerfit.coupon.controller;

import com.careerfit.coupon.dto.CouponRequest;
import com.careerfit.coupon.service.CouponService;
import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;

/** /api/admin/coupons : 관리자 쿠폰 관리 (A-06). 관리자만 쓸 수 있다. */
public class AdminCouponController {

    private final CouponService couponService;

    public AdminCouponController(CouponService couponService) {
        this.couponService = couponService;
    }

    public void registerRoutes(Router router) {
        router.get("/api/admin/coupons", Access.ADMIN, request -> Response.ok(couponService.getCoupons()));
        router.post("/api/admin/coupons", Access.ADMIN, this::register);
        router.patch("/api/admin/coupons/{couponId}/deactivate", Access.ADMIN, this::deactivate);
    }

    private Response register(Request request) {
        return Response.created(couponService.register(request.bodyAs(CouponRequest.class)));
    }

    private Response deactivate(Request request) {
        return Response.ok(couponService.deactivate(request.pathId("couponId")));
    }
}
