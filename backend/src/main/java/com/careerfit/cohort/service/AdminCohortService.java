package com.careerfit.cohort.service;

import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.dto.AdminCohortResponse;
import com.careerfit.cohort.dto.CohortRequest;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.domain.Course;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 관리자 기수 관리 (FR-ADM-02, 03): 목록·등록·수정·상태 변경 */
public class AdminCohortService {

    private final CohortRepository cohortRepository;
    private final CourseRepository courseRepository;

    public AdminCohortService(CohortRepository cohortRepository, CourseRepository courseRepository) {
        this.cohortRepository = cohortRepository;
        this.courseRepository = courseRepository;
    }

    /**
     * @param courseId null이면 모든 과정
     * @param status   null이면 모든 상태
     */
    public List<AdminCohortResponse> getCohorts(Long courseId, CohortStatus status) {
        // 과정 이름은 과정 목록을 한 번만 읽어 붙인다 (기수마다 과정을 조회하면 N+1)
        Map<Long, String> courseTitles = courseRepository.findAll().stream()
                .collect(Collectors.toMap(Course::getId, Course::getTitle));
        return cohortRepository.search(courseId, status).stream()
                .map(cohort -> AdminCohortResponse.of(cohort, courseTitles.get(cohort.getCourseId())))
                .toList();
    }

    public AdminCohortResponse register(CohortRequest request) {
        Course course = findCourse(request.courseId());
        Cohort cohort = Cohort.register(course.getId(), request.generation(), request.recruitStartAt(),
                request.recruitEndAt(), request.startDate(), request.endDate(), request.capacity(),
                request.minCapacity(), request.price(), request.earlyBirdPrice(), request.earlyBirdEndAt());
        return AdminCohortResponse.of(cohortRepository.save(cohort), course.getTitle());
    }

    /** 기수가 속한 과정은 바꿀 수 없다. 다른 과정의 기수가 필요하면 새로 등록한다. */
    public AdminCohortResponse update(long cohortId, CohortRequest request) {
        Cohort cohort = findCohort(cohortId);
        if (cohort.getCourseId() != request.courseId()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "기수의 과정은 바꿀 수 없습니다.");
        }
        Cohort changed = cohort.changeDetails(request.generation(), request.recruitStartAt(),
                request.recruitEndAt(), request.startDate(), request.endDate(), request.capacity(),
                request.minCapacity(), request.price(), request.earlyBirdPrice(), request.earlyBirdEndAt());
        return toResponse(cohortRepository.update(changed));
    }

    public AdminCohortResponse changeStatus(long cohortId, CohortStatus target) {
        Cohort changed = findCohort(cohortId).changeStatus(target);
        return toResponse(cohortRepository.update(changed));
    }

    private AdminCohortResponse toResponse(Cohort cohort) {
        return AdminCohortResponse.of(cohort, findCourse(cohort.getCourseId()).getTitle());
    }

    private Course findCourse(long courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "과정을 찾을 수 없습니다."));
    }

    private Cohort findCohort(long cohortId) {
        return cohortRepository.findById(cohortId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "기수를 찾을 수 없습니다."));
    }
}
