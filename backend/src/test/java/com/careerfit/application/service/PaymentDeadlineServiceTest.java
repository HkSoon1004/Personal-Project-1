package com.careerfit.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerfit.application.domain.ApplicationAnswers;
import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.InMemoryApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.InMemoryCohortRepository;
import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CourseCategory;
import com.careerfit.course.repository.InMemoryCourseRepository;
import com.careerfit.member.domain.Member;
import com.careerfit.member.repository.InMemoryMemberRepository;
import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.repository.InMemoryPaymentRepository;
import com.careerfit.support.MutableClock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 결제 기한 만료(FR-PAY-09)와 기한 24시간 전 안내 메일(FR-NTF-01).
 * 합격 시각(NOW)부터 시계를 앞으로 보내며 스케줄러가 할 일을 확인한다. 결제 기한은 NOW + 72시간이다.
 */
class PaymentDeadlineServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);

    private record SentMail(String to, String subject) {
    }

    private final MutableClock clock = new MutableClock(NOW, ZoneId.of("Asia/Seoul"));
    private final InMemoryApplicationRepository applications = new InMemoryApplicationRepository();
    private final InMemoryPaymentRepository payments = new InMemoryPaymentRepository();
    private final InMemoryCohortRepository cohorts = new InMemoryCohortRepository();
    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryMemberRepository members = new InMemoryMemberRepository();
    private final List<SentMail> sentMails = new ArrayList<>();
    private PaymentDeadlineService service;
    private long applicationId;
    private long cohortId;

    @BeforeEach
    void setUp() {
        long courseId = courses.save(Course.register("백엔드 부트캠프", CourseCategory.BACKEND, "요약", "리드", "설명",
                List.of(), List.of(), List.of(), "대상", List.of(), true)).getId();
        cohortId = cohorts.save(Cohort.register(courseId, 12, LocalDateTime.of(2026, 12, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59), LocalDate.of(2027, 1, 4), LocalDate.of(2027, 6, 25),
                30, 1, 1_000_000L)).getId();
        long memberId = members.save(Member.signUp("user01", "user01@example.com", "hash", "김서연",
                "01012345678", "06236", "서울시 강남구", null, NOW)).getId();
        CohortApplication submitted = applications.save(CohortApplication.submit(memberId, cohortId,
                new ApplicationAnswers("지원 동기", null, null), NOW));
        CohortApplication accepted = submitted.accept(NOW);
        applications.update(accepted);
        applicationId = accepted.getId();

        service = new PaymentDeadlineService(applications, payments, cohorts, courses, members,
                new ApplicationNotifier((to, subject, body) -> sentMails.add(new SentMail(to, subject))), clock);
    }

    private ApplicationStatus status() {
        return applications.findById(applicationId).orElseThrow().getStatus();
    }

    // ---- 기한 만료 ----

    @Test
    void 폐강된_기수의_합격자는_기한이_지나도_만료하지_않고_안내_메일도_보내지_않는다() {
        Cohort cohort = cohorts.findById(cohortId).orElseThrow();
        cohorts.updateStatusIf(cohort.changeStatus(CohortStatus.RECRUITING).cancel(), CohortStatus.SCHEDULED);

        clock.advance(Duration.ofHours(50)); // 기한 22시간 전: 원래는 안내 메일을 보낼 때
        assertThat(service.sendPaymentReminders()).isZero();
        clock.advance(Duration.ofHours(30)); // 기한이 지남
        assertThat(service.expireOverdueApplications()).isZero();

        assertThat(status()).isEqualTo(ApplicationStatus.ACCEPTED);
        assertThat(sentMails).isEmpty();
    }

    @Test
    void 결제_기한_전에는_만료하지_않고_기한_정각에_만료한다() {
        clock.advance(Duration.ofHours(72).minusSeconds(1));
        assertThat(service.expireOverdueApplications()).isZero();
        assertThat(status()).isEqualTo(ApplicationStatus.ACCEPTED);

        clock.advance(Duration.ofSeconds(1));
        assertThat(service.expireOverdueApplications()).isEqualTo(1);
        assertThat(status()).isEqualTo(ApplicationStatus.EXPIRED);
    }

    @Test
    void 기한_직전에_결제를_시작했으면_선점이_끝날_때까지_기다린다() {
        // 기한 5분 전에 결제를 시작했다 (선점은 기한 5분 뒤까지)
        payments.save(Payment.ready(applicationId, "CF-order", 1_000_000L, NOW.plusHours(72).minusMinutes(5)));

        clock.advance(Duration.ofHours(72).plusMinutes(1));
        assertThat(service.expireOverdueApplications()).isZero();
        assertThat(status()).isEqualTo(ApplicationStatus.ACCEPTED);

        clock.advance(Duration.ofMinutes(4));
        assertThat(service.expireOverdueApplications()).isEqualTo(1);
        assertThat(status()).isEqualTo(ApplicationStatus.EXPIRED);
    }

    @Test
    void 결제를_마친_지원서는_기한이_지나도_만료하지_않는다() {
        CohortApplication accepted = applications.findById(applicationId).orElseThrow();
        applications.updateIfStatus(accepted.confirm(NOW), ApplicationStatus.ACCEPTED);

        clock.advance(Duration.ofHours(100));

        assertThat(service.expireOverdueApplications()).isZero();
        assertThat(status()).isEqualTo(ApplicationStatus.CONFIRMED);
    }

    // ---- 기한 24시간 전 안내 ----

    @Test
    void 기한_24시간_전부터_안내_메일을_한_번만_보낸다() {
        clock.advance(Duration.ofHours(48).minusSeconds(1));
        assertThat(service.sendPaymentReminders()).isZero();

        clock.advance(Duration.ofSeconds(1)); // 기한 정확히 24시간 전
        assertThat(service.sendPaymentReminders()).isEqualTo(1);
        assertThat(sentMails).containsExactly(
                new SentMail("user01@example.com", "[커리어핏] 백엔드 부트캠프 12기 결제 기한 안내"));
        assertThat(applications.findById(applicationId).orElseThrow().getPaymentReminderSentAt())
                .isEqualTo(NOW.plusHours(48));

        clock.advance(Duration.ofHours(1));
        assertThat(service.sendPaymentReminders()).isZero();
        assertThat(sentMails).hasSize(1);
    }

    @Test
    void 서버가_잠들어_기한이_지난_뒤_깨어났으면_안내_메일을_보내지_않는다() {
        clock.advance(Duration.ofHours(72));

        assertThat(service.sendPaymentReminders()).isZero();
        assertThat(sentMails).isEmpty();
    }

    @Test
    void 결제를_마친_합격자에게는_안내_메일을_보내지_않는다() {
        CohortApplication accepted = applications.findById(applicationId).orElseThrow();
        applications.updateIfStatus(accepted.confirm(NOW), ApplicationStatus.ACCEPTED);
        clock.advance(Duration.ofHours(50));

        assertThat(service.sendPaymentReminders()).isZero();
    }
}
