package com.careerfit.application.service;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.dto.AdminApplicationResponse;
import com.careerfit.application.dto.CohortApplicationsResponse;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.dto.AdminCohortResponse;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.domain.Course;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.member.domain.Member;
import com.careerfit.member.repository.MemberRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 관리자 심사 (FR-REV-01~04). 기수별 지원자 목록과 합격·불합격 처리 */
public class AdminApplicationService {

    private final ApplicationRepository applicationRepository;
    private final CohortRepository cohortRepository;
    private final CourseRepository courseRepository;
    private final MemberRepository memberRepository;
    private final ApplicationNotifier notifier;
    private final Clock clock;

    public AdminApplicationService(ApplicationRepository applicationRepository, CohortRepository cohortRepository,
                                   CourseRepository courseRepository, MemberRepository memberRepository,
                                   ApplicationNotifier notifier, Clock clock) {
        this.applicationRepository = applicationRepository;
        this.cohortRepository = cohortRepository;
        this.courseRepository = courseRepository;
        this.memberRepository = memberRepository;
        this.notifier = notifier;
        this.clock = clock;
    }

    /**
     * 기수별 지원자 목록 (FR-REV-01). 비공개 과정의 기수도 볼 수 있다.
     *
     * @param status null이면 모든 상태
     */
    public CohortApplicationsResponse getApplications(long cohortId, ApplicationStatus status) {
        Cohort cohort = findCohort(cohortId);
        Course course = courseRepository.findById(cohort.getCourseId()).orElseThrow();
        List<CohortApplication> all = applicationRepository.findByCohortId(cohortId);

        // 상태별 개수는 필터와 상관없이 기수 전체로 센다 (화면 위쪽 현황과 탭에 쓴다).
        Map<String, Long> counts = new LinkedHashMap<>();
        for (ApplicationStatus s : ApplicationStatus.values()) {
            counts.put(s.name(), all.stream().filter(app -> app.getStatus() == s).count());
        }

        // 지금은 메모리 저장소라 지원서마다 회원을 찾아도 빠르다. DB를 붙이면 JOIN 한 번으로 바꾼다.
        List<AdminApplicationResponse> applications = all.stream()
                .filter(app -> status == null || app.getStatus() == status)
                .map(app -> AdminApplicationResponse.of(app, findMember(app.getMemberId())))
                .toList();

        return new CohortApplicationsResponse(AdminCohortResponse.of(cohort, course.getTitle()), counts, applications);
    }

    /**
     * 합격·불합격 처리 (FR-REV-02, 03). 합격하면 결제 기한을 72시간 뒤로 정하고 안내 메일을 보낸다.
     * 합격자 수는 정원을 넘을 수 있다 (FR-REV-04). 자리는 결제할 때 선점한다.
     * 심사중(SUBMITTED)이 아니면 400 INVALID_APPLICATION_STATUS.
     */
    public AdminApplicationResponse review(long applicationId, ApplicationStatus result) {
        CohortApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "지원서를 찾을 수 없습니다."));
        if (findCohort(application.getCohortId()).getStatus() == CohortStatus.CANCELED) {
            throw new BusinessException(ErrorCode.COHORT_CANCELED, "폐강된 기수의 지원서는 심사할 수 없습니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        CohortApplication reviewed = switch (result) {
            case ACCEPTED -> application.accept(now);
            case REJECTED -> application.reject(now);
            default -> throw new IllegalArgumentException("심사 결과가 아닙니다: " + result); // ReviewRequest가 먼저 막는다
        };
        // 그사이 회원이 취소했으면 SUBMITTED가 아니므로 저장하지 않는다 (나중 요청이 덮어쓰지 않게).
        if (!applicationRepository.updateIfStatus(reviewed, ApplicationStatus.SUBMITTED)) {
            throw new BusinessException(ErrorCode.INVALID_APPLICATION_STATUS);
        }
        CohortApplication saved = reviewed;

        // 저장이 끝난 뒤에 메일을 보낸다. 메일이 실패해도 심사 결과는 그대로 둔다 (ApplicationNotifier가 로그만 남김).
        Member member = findMember(saved.getMemberId());
        Cohort cohort = findCohort(saved.getCohortId());
        Course course = courseRepository.findById(cohort.getCourseId()).orElseThrow();
        if (saved.getStatus() == ApplicationStatus.ACCEPTED) {
            notifier.notifyAccepted(member, saved, cohort, course);
        } else {
            notifier.notifyRejected(member, cohort, course);
        }
        return AdminApplicationResponse.of(saved, member);
    }

    private Cohort findCohort(long cohortId) {
        return cohortRepository.findById(cohortId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "기수를 찾을 수 없습니다."));
    }

    /** 지원서를 낸 회원은 지워지지 않는다 (DB의 외래 키). 없으면 데이터가 잘못된 것이므로 500으로 둔다. */
    private Member findMember(long memberId) {
        return memberRepository.findById(memberId).orElseThrow();
    }
}
