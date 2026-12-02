package com.careerfit.course.service;

import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.dto.CohortResponse;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CourseCategory;
import com.careerfit.course.dto.CohortWithCourseResponse;
import com.careerfit.course.dto.CourseDetailResponse;
import com.careerfit.course.dto.CourseRef;
import com.careerfit.course.dto.CourseSummaryResponse;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 과정·기수 조회 (FR-CRS-01~03). 사용자 화면에는 공개된 과정만 보인다. */
public class CourseService {

    private final CourseRepository courseRepository;
    private final CohortRepository cohortRepository;

    public CourseService(CourseRepository courseRepository, CohortRepository cohortRepository) {
        this.courseRepository = courseRepository;
        this.cohortRepository = cohortRepository;
    }

    /**
     * 공개된 과정 목록과 각 과정의 기수.
     *
     * @param category null이면 모든 분야
     */
    public List<CourseSummaryResponse> getPublicCourses(CourseCategory category) {
        List<Course> courses = courseRepository.findPublic(category);
        if (courses.isEmpty()) {
            return List.of();
        }
        // 기수는 한 번에 가져와서 과정 id별로 나눈다. (과정마다 조회하면 N+1)
        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        Map<Long, List<CohortResponse>> cohortsByCourseId = cohortRepository.findByCourseIds(courseIds).stream()
                .collect(Collectors.groupingBy(Cohort::getCourseId,
                        Collectors.mapping(CohortResponse::from, Collectors.toList())));

        return courses.stream()
                .map(course -> CourseSummaryResponse.of(course,
                        cohortsByCourseId.getOrDefault(course.getId(), List.of())))
                .toList();
    }

    /** 과정 상세. 없거나 비공개인 과정은 404 NOT_FOUND (비공개 과정이 있다는 사실도 알리지 않는다). */
    public CourseDetailResponse getPublicCourse(long courseId) {
        Course course = courseRepository.findById(courseId)
                .filter(Course::isPublic)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "과정을 찾을 수 없습니다."));
        List<CohortResponse> cohorts = cohortRepository.findByCourseIds(List.of(courseId)).stream()
                .map(CohortResponse::from)
                .toList();
        return CourseDetailResponse.of(course, cohorts);
    }

    /** 기수 하나와 그 과정 (U-05 지원서 작성 화면). 없거나 비공개 과정의 기수면 404 NOT_FOUND. */
    public CohortWithCourseResponse getPublicCohort(long cohortId) {
        Cohort cohort = cohortRepository.findById(cohortId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "기수를 찾을 수 없습니다."));
        Course course = courseRepository.findById(cohort.getCourseId())
                .filter(Course::isPublic)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "기수를 찾을 수 없습니다."));
        return new CohortWithCourseResponse(CourseRef.from(course), CohortResponse.from(cohort));
    }
}
