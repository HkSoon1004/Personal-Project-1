package com.careerfit.cohort.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerfit.application.domain.ApplicationAnswers;
import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.InMemoryApplicationRepository;
import com.careerfit.application.service.ApplicationNotifier;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.InMemoryCohortRepository;
import com.careerfit.coupon.repository.InMemoryCouponRepository;
import com.careerfit.coupon.service.CouponService;
import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CourseCategory;
import com.careerfit.course.repository.InMemoryCourseRepository;
import com.careerfit.global.lock.KeyedLocks;
import com.careerfit.global.mail.Mailer;
import com.careerfit.member.domain.Member;
import com.careerfit.member.repository.InMemoryMemberRepository;
import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.payment.gateway.PaymentGatewayException;
import com.careerfit.payment.repository.InMemoryPaymentRepository;
import com.careerfit.payment.service.PaymentNotifier;
import com.careerfit.refund.domain.RefundPolicy;
import com.careerfit.refund.domain.RefundStatus;
import com.careerfit.refund.repository.InMemoryRefundRepository;
import com.careerfit.refund.service.RefundService;
import com.careerfit.support.FakePaymentGateway;
import com.careerfit.support.MutableClock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 폐강 배치 (FR-EXT-04).
 * 기수: 모집 마감 2026-12-10 23:59:59, 정원 10명, 최소 3명, 1,000,000원. 지금은 마감 1초 전.
 */
class CohortCancellationServiceTest {

    private static final LocalDateTime RECRUIT_END = LocalDateTime.of(2026, 12, 10, 23, 59, 59);
    private static final long PRICE = 1_000_000L;

    private final MutableClock clock = new MutableClock(RECRUIT_END.minusSeconds(1), ZoneId.of("Asia/Seoul"));
    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryCohortRepository cohorts = new InMemoryCohortRepository();
    private final InMemoryApplicationRepository applications = new InMemoryApplicationRepository();
    private final InMemoryPaymentRepository payments = new InMemoryPaymentRepository();
    private final InMemoryRefundRepository refunds = new InMemoryRefundRepository();
    private final InMemoryMemberRepository members = new InMemoryMemberRepository();
    private final FakePaymentGateway gateway = new FakePaymentGateway();
    private final List<String> mails = new ArrayList<>();
    private CohortCancellationService service;
    private long courseId;
    private int memberSequence = 0;

    @BeforeEach
    void setUp() {
        courseId = courses.save(Course.register("백엔드 부트캠프", CourseCategory.BACKEND, "요약", "리드", "설명",
                List.of(), List.of(), List.of(), "대상", List.of(), true)).getId();
        Mailer mailer = (to, subject, body) -> mails.add(to + " " + subject);
        RefundService refundService = new RefundService(payments, refunds, applications, cohorts, courses, members,
                gateway, new PaymentNotifier(mailer), new RefundPolicy(),
                new CouponService(new InMemoryCouponRepository(), clock), new KeyedLocks(), clock);
        service = new CohortCancellationService(cohorts, courses, applications, payments, members, refundService,
                new ApplicationNotifier(mailer), clock);
    }

    /** 모집 중인 기수 (정원 10명, 최소 3명) */
    private long recruitingCohort() {
        Cohort cohort = Cohort.register(courseId, 12, LocalDateTime.of(2026, 11, 20, 0, 0), RECRUIT_END,
                LocalDate.of(2027, 1, 4), LocalDate.of(2027, 6, 25), 10, 3, PRICE);
        long id = cohorts.save(cohort).getId();
        cohorts.updateStatusIf(cohorts.findById(id).orElseThrow().changeStatus(CohortStatus.RECRUITING),
                CohortStatus.SCHEDULED);
        return id;
    }

    private long member() {
        String loginId = "user0" + (++memberSequence);
        return members.save(Member.signUp(loginId, loginId + "@example.com", "hash", "회원" + memberSequence,
                "01012345678", "06236", "서울시 강남구", null, LocalDateTime.of(2026, 11, 1, 0, 0))).getId();
    }

    private CohortApplication application(long cohortId, ApplicationStatus status) {
        LocalDateTime at = LocalDateTime.of(2026, 12, 1, 10, 0);
        CohortApplication submitted = applications.save(CohortApplication.submit(member(), cohortId,
                new ApplicationAnswers("지원 동기", null, null), at));
        CohortApplication changed = switch (status) {
            case SUBMITTED -> submitted;
            case ACCEPTED -> submitted.accept(at);
            case CONFIRMED -> submitted.accept(at).confirm(at);
            default -> throw new IllegalArgumentException(status.name());
        };
        return changed == submitted ? submitted : applications.update(changed);
    }

    /** 결제를 마친 수강 확정자 (자리 1개 확정) */
    private CohortApplication paid(long cohortId) {
        CohortApplication confirmed = application(cohortId, ApplicationStatus.CONFIRMED);
        cohorts.reserveSeat(cohortId);
        LocalDateTime at = LocalDateTime.of(2026, 12, 2, 10, 0);
        payments.save(Payment.ready(confirmed.getId(), "CF-" + UUID.randomUUID(), PRICE, at)
                .approve("pay-" + confirmed.getId(), "카드", at, at));
        return confirmed;
    }

    /** 결제창을 열어 자리를 잡아 둔 합격자 (READY) */
    private void paying(long cohortId) {
        CohortApplication accepted = application(cohortId, ApplicationStatus.ACCEPTED);
        cohorts.reserveSeat(cohortId);
        payments.save(Payment.ready(accepted.getId(), "CF-" + UUID.randomUUID(), PRICE, LocalDateTime.now(clock)));
    }

    private CohortStatus status(long cohortId) {
        return cohorts.findById(cohortId).orElseThrow().getStatus();
    }

    private ApplicationStatus status(CohortApplication application) {
        return applications.findById(application.getId()).orElseThrow().getStatus();
    }

    @Test
    void 모집_마감_전에는_인원이_모자라도_폐강하지_않는다() {
        long cohortId = recruitingCohort();
        paid(cohortId);

        assertThat(service.cancelUnderfilledCohorts()).isZero();
        assertThat(status(cohortId)).isEqualTo(CohortStatus.RECRUITING);
    }

    @Test
    void 모집_마감_시각이_되면_최소_인원보다_적은_기수를_폐강하고_수강_확정자를_전액_환불한다() {
        long cohortId = recruitingCohort();
        CohortApplication first = paid(cohortId);
        CohortApplication second = paid(cohortId);
        clock.advance(Duration.ofSeconds(1)); // 마감 시각 정각

        assertThat(service.cancelUnderfilledCohorts()).isEqualTo(1);

        assertThat(status(cohortId)).isEqualTo(CohortStatus.CANCELED);
        assertThat(status(first)).isEqualTo(ApplicationStatus.REFUNDED);
        assertThat(status(second)).isEqualTo(ApplicationStatus.REFUNDED);
        assertThat(gateway.cancelCalls()).hasSize(2)
                .allSatisfy(call -> {
                    assertThat(call.reason()).isEqualTo("폐강");
                    assertThat(call.cancelAmount()).isNull(); // 전액
                });
        assertThat(cohorts.findById(cohortId).orElseThrow().getReservedCount()).isZero();
    }

    @Test
    void 확정_인원이_최소_인원_이상이면_폐강하지_않는다() {
        long cohortId = recruitingCohort();
        paid(cohortId);
        paid(cohortId);
        paid(cohortId);
        clock.advance(Duration.ofSeconds(1));

        assertThat(service.cancelUnderfilledCohorts()).isZero();
        assertThat(status(cohortId)).isEqualTo(CohortStatus.RECRUITING);
        assertThat(gateway.cancelCalls()).isEmpty();
    }

    @Test
    void 결제_중인_자리는_확정_인원에_넣지_않는다() {
        long cohortId = recruitingCohort();
        paid(cohortId);
        paid(cohortId);
        paying(cohortId); // 찬 자리는 3개지만 확정은 2명
        clock.advance(Duration.ofSeconds(1));

        assertThat(service.cancelUnderfilledCohorts()).isEqualTo(1);
        assertThat(status(cohortId)).isEqualTo(CohortStatus.CANCELED);
    }

    @Test
    void 심사중_합격_지원서는_상태를_그대로_두고_진행_중이던_지원자_모두에게_폐강_안내를_보낸다() {
        long cohortId = recruitingCohort();
        CohortApplication submitted = application(cohortId, ApplicationStatus.SUBMITTED);
        CohortApplication accepted = application(cohortId, ApplicationStatus.ACCEPTED);
        paid(cohortId);
        clock.advance(Duration.ofSeconds(1));

        service.cancelUnderfilledCohorts();

        assertThat(status(submitted)).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(status(accepted)).isEqualTo(ApplicationStatus.ACCEPTED);
        assertThat(mails).filteredOn(mail -> mail.endsWith("12기 폐강 안내")).hasSize(3);
        assertThat(mails).filteredOn(mail -> mail.endsWith("12기 환불 완료 안내")).hasSize(1);
    }

    @Test
    void 한_명의_환불이_실패해도_폐강과_다른_회원_환불은_진행되고_실패한_환불은_재시도를_기다린다() {
        long cohortId = recruitingCohort();
        CohortApplication first = paid(cohortId);
        CohortApplication second = paid(cohortId);
        gateway.failNextCancel(new PaymentGatewayException("PROVIDER_ERROR", "일시적인 오류입니다.", true));
        clock.advance(Duration.ofSeconds(1));

        service.cancelUnderfilledCohorts();

        assertThat(status(cohortId)).isEqualTo(CohortStatus.CANCELED);
        // 처음 환불한 한 명만 실패한다 (어느 쪽이 먼저인지는 상관없다)
        assertThat(List.of(status(first), status(second)))
                .containsExactlyInAnyOrder(ApplicationStatus.CONFIRMED, ApplicationStatus.REFUNDED);
        assertThat(refunds.findByStatus(RefundStatus.FAILED)).hasSize(1);
    }

    @Test
    void 이미_폐강한_기수는_다시_처리하지_않는다() {
        long cohortId = recruitingCohort();
        paid(cohortId);
        clock.advance(Duration.ofSeconds(1));
        service.cancelUnderfilledCohorts();

        assertThat(service.cancelUnderfilledCohorts()).isZero();
        assertThat(gateway.cancelCalls()).hasSize(1);
    }

    @Test
    void 모집_전이나_개강한_기수는_마감이_지나도_폐강하지_않는다() {
        long scheduled = cohorts.save(Cohort.register(courseId, 13, LocalDateTime.of(2026, 11, 20, 0, 0),
                RECRUIT_END, LocalDate.of(2027, 1, 4), LocalDate.of(2027, 6, 25), 10, 3, PRICE)).getId();
        long started = recruitingCohort();
        Cohort cohort = cohorts.findById(started).orElseThrow();
        cohorts.updateStatusIf(cohort.changeStatus(CohortStatus.CLOSED), CohortStatus.RECRUITING);
        cohorts.updateStatusIf(cohorts.findById(started).orElseThrow().changeStatus(CohortStatus.IN_PROGRESS),
                CohortStatus.CLOSED);
        clock.advance(Duration.ofDays(1));

        assertThat(service.cancelUnderfilledCohorts()).isZero();
        assertThat(status(scheduled)).isEqualTo(CohortStatus.SCHEDULED);
        assertThat(status(started)).isEqualTo(CohortStatus.IN_PROGRESS);
        assertThat(payments.findByStatusIn(List.of(PaymentStatus.CANCELED))).isEmpty();
    }
}
