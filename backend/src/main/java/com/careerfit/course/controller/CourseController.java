package com.careerfit.course.controller;

import com.careerfit.course.domain.CourseCategory;
import com.careerfit.course.service.CourseService;
import com.careerfit.global.http.Access;
import com.careerfit.global.http.Request;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;

/** /api/courses : 과정 목록·상세. 비회원도 볼 수 있다. */
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    public void registerRoutes(Router router) {
        router.get("/api/courses", Access.PUBLIC, this::getCourses);
        router.get("/api/courses/{courseId}", Access.PUBLIC, this::getCourse);
        router.get("/api/cohorts/{cohortId}", Access.PUBLIC, this::getCohort);
    }

    /** GET /api/cohorts/{cohortId} : 기수 하나와 그 과정 (지원서 작성 화면 위쪽 요약) */
    private Response getCohort(Request request) {
        return Response.ok(courseService.getPublicCohort(request.pathId("cohortId")));
    }

    /** GET /api/courses?category=BACKEND (category를 빼면 전체) */
    private Response getCourses(Request request) {
        String category = request.queryParam("category");
        CourseCategory filter = (category == null || category.isBlank()) ? null : CourseCategory.from(category);
        return Response.ok(courseService.getPublicCourses(filter));
    }

    private Response getCourse(Request request) {
        return Response.ok(courseService.getPublicCourse(request.pathId("courseId")));
    }
}
