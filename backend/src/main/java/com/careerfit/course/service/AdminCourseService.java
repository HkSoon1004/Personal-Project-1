package com.careerfit.course.service;

import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.domain.Course;
import com.careerfit.course.dto.AdminCourseResponse;
import com.careerfit.course.dto.AdminCourseSummaryResponse;
import com.careerfit.course.dto.CourseRequest;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 관리자 과정 관리 (FR-ADM-01): 목록·상세·등록·수정. 비공개 과정도 모두 보인다. */
public class AdminCourseService {

    private final CourseRepository courseRepository;
    private final CohortRepository cohortRepository;

    public AdminCourseService(CourseRepository courseRepository, CohortRepository cohortRepository) {
        this.courseRepository = courseRepository;
        this.cohortRepository = cohortRepository;
    }

    public List<AdminCourseSummaryResponse> getCourses() {
        List<Course> courses = courseRepository.findAll();
        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        // 기수 수는 한 번에 세서 과정별로 나눈다 (N+1 방지)
        Map<Long, Long> cohortCounts = cohortRepository.findByCourseIds(courseIds).stream()
                .collect(Collectors.groupingBy(Cohort::getCourseId, Collectors.counting()));
        return courses.stream()
                .map(course -> AdminCourseSummaryResponse.of(course,
                        cohortCounts.getOrDefault(course.getId(), 0L).intValue()))
                .toList();
    }

    public AdminCourseResponse getCourse(long courseId) {
        return AdminCourseResponse.from(findCourse(courseId));
    }

    public AdminCourseResponse register(CourseRequest request) {
        Course course = Course.register(request.title(), request.category(), request.summary(), request.lead(),
                request.description(), request.highlights(), request.tools(), request.curriculum(),
                request.targetAudience(), request.faq(), request.isPublic());
        return AdminCourseResponse.from(courseRepository.save(course));
    }

    public AdminCourseResponse update(long courseId, CourseRequest request) {
        Course changed = findCourse(courseId).changeContent(request.title(), request.category(), request.summary(),
                request.lead(), request.description(), request.highlights(), request.tools(), request.curriculum(),
                request.targetAudience(), request.faq(), request.isPublic());
        return AdminCourseResponse.from(courseRepository.update(changed));
    }

    private Course findCourse(long courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "과정을 찾을 수 없습니다."));
    }
}
