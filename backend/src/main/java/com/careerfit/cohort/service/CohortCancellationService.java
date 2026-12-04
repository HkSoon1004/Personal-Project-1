package com.careerfit.cohort.service;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.application.service.ApplicationNotifier;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.domain.Course;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.member.repository.MemberRepository;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.payment.repository.PaymentRepository;
import com.careerfit.refund.service.RefundService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 폐강 배치 (FR-EXT-04). 스케줄러가 1분마다 부른다.
 *
 * 모집 마감 시각이 지났는데 확정 인원이 최소 개강 인원보다 적은 기수를 폐강(CANCELED)하고,
 * 수강 확정자 전원에게 전액 환불한다. 환불이 실패한 건은 환불 재시도(FR-RFD-05)가 이어서 처리한다.
 *
 * 확정 인원 = 찬 자리(reservedCount) - 결제 중(READY)인 자리. 찬 자리는 "결제 중 + 결제 완료"이기 때문이다 (db-design.md 8.1).
 * 결제 중인 회원은 확정 인원에 넣지 않는다. 폐강 뒤에는 결제 승인이 막히므로(PaymentService) 그 결제는 완료되지 않는다.
 *
 * 심사중·합격(결제 대기) 지원서는 상태를 바꾸지 않는다 (2026-12-04 결정). 기수가 폐강이면 심사·결제가 막히고
 * 결제 기한 스케줄러도 건너뛰며, 화면은 "폐강"으로 보여 준다. 이 회원들에게는 폐강 안내 메일만 보낸다.
 */
public class CohortCancellationService {

    private static final Logger log = LoggerFactory.getLogger(CohortCancellationService.class);

    /** 폐강 안내 메일을 받는 지원서: 아직 진행 중이던 지원서 */
    private static final Set<ApplicationStatus> NOTIFIED = Set.of(
            ApplicationStatus.SUBMITTED, ApplicationStatus.ACCEPTED, ApplicationStatus.CONFIRMED);

    private final CohortRepository cohortRepository;
    private final CourseRepository courseRepository;
    private final ApplicationRepository applicationRepository;
    private final PaymentRepository paymentRepository;
    private final MemberRepository memberRepository;
    private final RefundService refundService;
    private final ApplicationNotifier notifier;
    private final Clock clock;

    public CohortCancellationService(CohortRepository cohortRepository, CourseRepository courseRepository,
                                     ApplicationRepository applicationRepository, PaymentRepository paymentRepository,
                                     MemberRepository memberRepository, RefundService refundService,
                                     ApplicationNotifier notifier, Clock clock) {
        this.cohortRepository = cohortRepository;
        this.courseRepository = courseRepository;
        this.applicationRepository = applicationRepository;
        this.paymentRepository = paymentRepository;
        this.memberRepository = memberRepository;
        this.refundService = refundService;
        this.notifier = notifier;
        this.clock = clock;
    }

    /**
     * 인원이 모자란 기수를 찾아 폐강한다.
     *
     * @return 폐강한 기수 수
     */
    public int cancelUnderfilledCohorts() {
        LocalDateTime now = LocalDateTime.now(clock);
        int canceled = 0;
        for (Cohort cohort : cohortRepository.search(null, null)) {
            if (!cohort.isRecruitEndedBeforeStart(now)) {
                continue;
            }
            int confirmed = confirmedCount(cohort);
            if (!cohort.isBelowMinCapacity(confirmed)) {
                continue;
            }
            // 그사이 관리자가 상태를 바꿨으면 폐강하지 않는다 (다음 실행에서 다시 판단한다).
            if (!cohortRepository.updateStatusIf(cohort.cancel(), cohort.getStatus())) {
                continue;
            }
            log.info("폐강 (기수 id {}): 확정 {}명 < 최소 {}명", cohort.getId(), confirmed, cohort.getMinCapacity());
            closeApplications(cohort);
            canceled++;
        }
        return canceled;
    }

    private int confirmedCount(Cohort cohort) {
        long paying = applicationRepository.findByCohortId(cohort.getId()).stream()
                .flatMap(application -> paymentRepository.findByApplicationId(application.getId()).stream())
                .filter(payment -> payment.getStatus() == PaymentStatus.READY)
                .count();
        return cohort.getReservedCount() - (int) paying;
    }

    /** 수강 확정자는 전액 환불하고, 진행 중이던 지원자 모두에게 폐강 안내 메일을 보낸다. */
    private void closeApplications(Cohort cohort) {
        Course course = courseRepository.findById(cohort.getCourseId()).orElseThrow();
        for (CohortApplication application : applicationRepository.findByCohortId(cohort.getId())) {
            if (!NOTIFIED.contains(application.getStatus())) {
                continue;
            }
            boolean paid = application.getStatus() == ApplicationStatus.CONFIRMED;
            memberRepository.findById(application.getMemberId())
                    .ifPresent(member -> notifier.notifyCohortCanceled(member, cohort, course, paid));
            if (paid) {
                try {
                    refundService.refundForCanceledCohort(application.getId());
                } catch (RuntimeException e) {
                    // 한 명의 환불 오류가 나머지 회원의 환불을 막지 않게 한다.
                    log.error("폐강 환불 중 오류. 수동 확인 필요 (지원서 id {})", application.getId(), e);
                }
            }
        }
    }
}
