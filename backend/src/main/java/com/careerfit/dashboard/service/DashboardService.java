package com.careerfit.dashboard.service;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.dashboard.dto.DashboardResponse;
import com.careerfit.dashboard.dto.DashboardResponse.RecruitingCohort;
import com.careerfit.refund.repository.RefundRepository;
import com.careerfit.refund.service.AdminPaymentService;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;

/**
 * 관리자 대시보드 (FR-ADM-04, A-01). 여러 도메인의 숫자를 모아 보여 주기만 하고 아무것도 바꾸지 않는다.
 */
public class DashboardService {

    private static final int RECENT_PAYMENT_LIMIT = 5;

    private final CohortRepository cohortRepository;
    private final CourseRepository courseRepository;
    private final ApplicationRepository applicationRepository;
    private final RefundRepository refundRepository;
    private final AdminPaymentService adminPaymentService;
    private final Clock clock;

    public DashboardService(CohortRepository cohortRepository, CourseRepository courseRepository,
                            ApplicationRepository applicationRepository, RefundRepository refundRepository,
                            AdminPaymentService adminPaymentService, Clock clock) {
        this.cohortRepository = cohortRepository;
        this.courseRepository = courseRepository;
        this.applicationRepository = applicationRepository;
        this.refundRepository = refundRepository;
        this.adminPaymentService = adminPaymentService;
        this.clock = clock;
    }

    public DashboardResponse getDashboard() {
        List<RecruitingCohort> recruiting = cohortRepository.search(null, CohortStatus.RECRUITING).stream()
                .sorted(Comparator.comparing(Cohort::getRecruitEndAt))
                .map(this::toRecruitingCohort)
                .toList();
        LocalDate monday = LocalDate.now(clock).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        return new DashboardResponse(
                recruiting.size(),
                applicationRepository.countByStatus(ApplicationStatus.SUBMITTED),
                applicationRepository.countByStatus(ApplicationStatus.ACCEPTED),
                refundRepository.countRequestedSince(monday.atStartOfDay()),
                recruiting,
                adminPaymentService.getRecentPayments(RECENT_PAYMENT_LIMIT));
    }

    private RecruitingCohort toRecruitingCohort(Cohort cohort) {
        List<CohortApplication> applications = applicationRepository.findByCohortId(cohort.getId());
        return new RecruitingCohort(
                cohort.getId(),
                courseRepository.findById(cohort.getCourseId()).orElseThrow().getTitle(),
                cohort.getGeneration(),
                cohort.getRecruitEndAt(),
                applications.stream().filter(app -> app.getStatus() != ApplicationStatus.CANCELED).count(),
                count(applications, ApplicationStatus.SUBMITTED),
                count(applications, ApplicationStatus.ACCEPTED),
                count(applications, ApplicationStatus.CONFIRMED),
                cohort.getCapacity());
    }

    private static long count(List<CohortApplication> applications, ApplicationStatus status) {
        return applications.stream().filter(app -> app.getStatus() == status).count();
    }
}
