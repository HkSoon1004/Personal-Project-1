package com.careerfit.dashboard.controller;

import com.careerfit.dashboard.service.DashboardService;
import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;

/** 관리자 대시보드 (A-01). 관리자만 쓸 수 있다. */
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    public void registerRoutes(Router router) {
        router.get("/api/admin/dashboard", Access.ADMIN, this::getDashboard);
    }

    private Response getDashboard(Request request) {
        return Response.ok(dashboardService.getDashboard());
    }
}
