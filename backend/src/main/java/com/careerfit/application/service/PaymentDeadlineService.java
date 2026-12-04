package com.careerfit.application.service;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.domain.Course;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.member.domain.Member;
import com.careerfit.member.repository.MemberRepository;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.payment.repository.PaymentRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 합격자의 결제 기한 관리. 스케줄러가 1분마다 부른다.
 * <ul>
 *   <li>결제 기한이 지난 합격(ACCEPTED) 지원서를 기한 만료(EXPIRED)로 바꾼다 (FR-PAY-09)</li>
 *   <li>결제 기한 24시간 전에 안내 메일을 한 번 보낸다 (FR-NTF-01)</li>
 * </ul>
 * 지원서는 updateIfStatus(..., ACCEPTED)로만 바꾼다. 그사이 회원이 결제를 마쳐 CONFIRMED가 됐으면 바꾸지 않는다.
 */
public class PaymentDeadlineService {

    private static final Logger log = LoggerFactory.getLogger(PaymentDeadlineService.class);

    private final ApplicationRepository applicationRepository;
    private final PaymentRepository paymentRepository;
    private final CohortRepository cohortRepository;
    private final CourseRepository courseRepository;
    private final MemberRepository memberRepository;
    private final ApplicationNotifier notifier;
    private final Clock clock;

    public PaymentDeadlineService(ApplicationRepository applicationRepository, PaymentRepository paymentRepository,
                                  CohortRepository cohortRepository, CourseRepository courseRepository,
                                  MemberRepository memberRepository, ApplicationNotifier notifier, Clock clock) {
        this.applicationRepository = applicationRepository;
        this.paymentRepository = paymentRepository;
        this.cohortRepository = cohortRepository;
        this.courseRepository = courseRepository;
        this.memberRepository = memberRepository;
        this.notifier = notifier;
        this.clock = clock;
    }

    /**
     * 결제 기한이 지난 합격 지원서를 만료시킨다.
     * 단, 기한 직전에 결제를 시작해 아직 선점(10분)이 남아 있으면 결제를 마칠 수 있게 기다린다.
     * 선점이 끝나면 다음 실행에서 만료된다.
     *
     * @return 만료시킨 지원서 수
     */
    public int expireOverdueApplications() {
        LocalDateTime now = now();
        int expired = 0;
        for (CohortApplication application : applicationRepository.findAcceptedDueBefore(now)) {
            if (hasActiveReservation(application.getId(), now) || isCohortCanceled(application)) {
                continue;
            }
            if (applicationRepository.updateIfStatus(application.expire(now), ApplicationStatus.ACCEPTED)) {
                expired++;
                log.info("결제 기한 만료 (지원서 id {})", application.getId());
            }
        }
        return expired;
    }

    /**
     * 결제 기한이 24시간 안으로 남은 합격자에게 안내 메일을 보낸다. 지원서마다 한 번만 보낸다.
     * 보냈다는 기록을 먼저 저장하고 메일을 보낸다. 그래서 같은 메일이 두 번 가지 않는다 (대신 메일이 실패하면 다시 보내지 않는다).
     *
     * @return 보낸 메일 수
     */
    public int sendPaymentReminders() {
        LocalDateTime now = now();
        int sent = 0;
        LocalDateTime dueBefore = now.plus(CohortApplication.PAYMENT_REMINDER_BEFORE);
        for (CohortApplication application : applicationRepository.findAcceptedDueBefore(dueBefore)) {
            if (!application.needsPaymentReminder(now) || isCohortCanceled(application)) {
                continue;
            }
            CohortApplication marked = application.markPaymentReminderSent(now);
            if (!applicationRepository.updateIfStatus(marked, ApplicationStatus.ACCEPTED)) {
                continue;
            }
            Member member = memberRepository.findById(marked.getMemberId()).orElseThrow();
            Cohort cohort = cohortRepository.findById(marked.getCohortId()).orElseThrow();
            Course course = courseRepository.findById(cohort.getCourseId()).orElseThrow();
            notifier.notifyPaymentReminder(member, marked, cohort, course);
            sent++;
        }
        return sent;
    }

    /** 폐강된 기수의 합격자는 결제할 수 없으므로 기한 만료·안내 메일을 하지 않는다 (폐강 안내 메일을 이미 받았다) */
    private boolean isCohortCanceled(CohortApplication application) {
        return cohortRepository.findById(application.getCohortId())
                .map(cohort -> cohort.getStatus() == CohortStatus.CANCELED)
                .orElse(false);
    }

    /** 선점 시간이 남은 결제(READY)가 있는지 = 회원이 지금 결제 중인지 */
    private boolean hasActiveReservation(long applicationId, LocalDateTime now) {
        return paymentRepository.findByApplicationId(applicationId).stream()
                .anyMatch(payment -> payment.getStatus() == PaymentStatus.READY && !payment.isReservationExpired(now));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
