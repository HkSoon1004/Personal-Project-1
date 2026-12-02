package com.careerfit.course.controller;

import com.careerfit.course.domain.CourseCategory;
import com.careerfit.course.service.CourseService;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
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
    }

    /** GET /api/courses?category=BACKEND (category를 빼면 전체) */
    private Response getCourses(Request request) {
        String category = request.queryParam("category");
        CourseCategory filter = (category == null || category.isBlank()) ? null : CourseCategory.from(category);
        return Response.ok(courseService.getPublicCourses(filter));
    }

    private Response getCourse(Request request) {
        return Response.ok(courseService.getPublicCourse(parseId(request.pathVariable("courseId"))));
    }

    /** /api/courses/abc 처럼 숫자가 아닌 id는 그런 과정이 없는 것으로 본다. */
    private static long parseId(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "과정을 찾을 수 없습니다.");
        }
    }
}
