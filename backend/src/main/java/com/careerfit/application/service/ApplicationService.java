package com.careerfit.application.service;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.dto.ApplicationRequest;
import com.careerfit.application.dto.ApplicationResponse;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.domain.Course;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** 회원의 지원서 제출·조회·취소 (FR-APP-01~05) */
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final CohortRepository cohortRepository;
    private final CourseRepository courseRepository;
    private final Clock clock;

    public ApplicationService(ApplicationRepository applicationRepository, CohortRepository cohortRepository,
                              CourseRepository courseRepository, Clock clock) {
        this.applicationRepository = applicationRepository;
        this.cohortRepository = cohortRepository;
        this.courseRepository = courseRepository;
        this.clock = clock;
    }

    /**
     * 지원서 제출 (FR-APP-01, 02).
     * - 없는 기수이거나 비공개 과정의 기수면 404 NOT_FOUND
     * - 모집 중(RECRUITING)이 아니면 400 COHORT_NOT_RECRUITING
     * - 같은 기수에 이미 지원했으면(취소한 지원서 포함) 409 DUPLICATE_APPLICATION
     */
    public ApplicationResponse submit(long memberId, long cohortId, ApplicationRequest request) {
        Cohort cohort = cohortRepository.findById(cohortId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "기수를 찾을 수 없습니다."));
        Course course = courseRepository.findById(cohort.getCourseId())
                .filter(Course::isPublic)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "기수를 찾을 수 없습니다."));
        if (cohort.getStatus() != CohortStatus.RECRUITING) {
            throw new BusinessException(ErrorCode.COHORT_NOT_RECRUITING);
        }
        // 먼저 확인해서 알기 쉬운 에러를 주고, 동시에 두 번 누른 경우는 저장소의 save가 마지막으로 막는다.
        if (applicationRepository.existsByMemberIdAndCohortId(memberId, cohortId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_APPLICATION);
        }

        CohortApplication saved = applicationRepository.save(
                CohortApplication.submit(memberId, cohortId, request.toAnswers(), now()));
        return ApplicationResponse.of(saved, cohort, course);
    }

    /** 내 지원 현황 (FR-APP-04). 최근에 지원한 순. */
    public List<ApplicationResponse> getMyApplications(long memberId) {
        // 지금은 메모리 저장소라 지원서마다 기수·과정을 찾아도 빠르다. DB를 붙이면 JOIN 한 번으로 바꾼다.
        return applicationRepository.findByMemberId(memberId).stream()
                .map(this::toResponse)
                .toList();
    }

    /** 내 지원서 하나 (지원 완료 화면). 다른 회원의 지원서면 403 FORBIDDEN. */
    public ApplicationResponse getMyApplication(long memberId, long applicationId) {
        return toResponse(findOwnApplication(memberId, applicationId));
    }

    /** 지원 취소 (FR-APP-03). 심사중(SUBMITTED)이 아니면 400 INVALID_APPLICATION_STATUS. */
    public ApplicationResponse cancel(long memberId, long applicationId) {
        CohortApplication canceled = findOwnApplication(memberId, applicationId).cancel(now());
        // 그사이 관리자가 심사했으면 SUBMITTED가 아니므로 저장하지 않는다 (나중 요청이 덮어쓰지 않게).
        if (!applicationRepository.updateIfStatus(canceled, ApplicationStatus.SUBMITTED)) {
            throw new BusinessException(ErrorCode.INVALID_APPLICATION_STATUS);
        }
        return toResponse(canceled);
    }

    private CohortApplication findOwnApplication(long memberId, long applicationId) {
        CohortApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "지원서를 찾을 수 없습니다."));
        if (!application.isOwnedBy(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "본인의 지원서만 볼 수 있습니다.");
        }
        return application;
    }

    private ApplicationResponse toResponse(CohortApplication application) {
        // 지원서가 있는 기수·과정은 지워지지 않는다 (DB의 외래 키). 없으면 데이터가 잘못된 것이므로 500으로 둔다.
        Cohort cohort = cohortRepository.findById(application.getCohortId()).orElseThrow();
        Course course = courseRepository.findById(cohort.getCourseId()).orElseThrow();
        return ApplicationResponse.of(application, cohort, course);
    }

    /**
     * 지금 시각을 초 단위로 자른 값.
     * DB의 DATETIME이 초까지만 저장하고, 응답 시각("2026-12-02T22:30:13")을 브라우저가 그대로 읽을 수 있게 하기 위해서다.
     */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
