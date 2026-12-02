package com.careerfit.course.controller;

import com.careerfit.course.dto.CourseRequest;
import com.careerfit.course.service.AdminCourseService;
import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;

/** /api/admin/courses : 관리자 과정 관리 (A-02). 관리자만 쓸 수 있다. */
public class AdminCourseController {

    private final AdminCourseService adminCourseService;

    public AdminCourseController(AdminCourseService adminCourseService) {
        this.adminCourseService = adminCourseService;
    }

    public void registerRoutes(Router router) {
        router.get("/api/admin/courses", Access.ADMIN, request -> Response.ok(adminCourseService.getCourses()));
        router.get("/api/admin/courses/{courseId}", Access.ADMIN, this::getCourse);
        router.post("/api/admin/courses", Access.ADMIN, this::register);
        router.put("/api/admin/courses/{courseId}", Access.ADMIN, this::update);
    }

    private Response getCourse(Request request) {
        return Response.ok(adminCourseService.getCourse(request.pathId("courseId")));
    }

    private Response register(Request request) {
        return Response.created(adminCourseService.register(request.bodyAs(CourseRequest.class)));
    }

    /** 수정과 비공개 처리를 함께 한다. 숨기려면 isPublic을 false로 보낸다. */
    private Response update(Request request) {
        return Response.ok(adminCourseService.update(request.pathId("courseId"), request.bodyAs(CourseRequest.class)));
    }
}
