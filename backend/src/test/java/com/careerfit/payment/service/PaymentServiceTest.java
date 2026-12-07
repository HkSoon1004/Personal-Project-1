package com.careerfit.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.application.domain.ApplicationAnswers;
import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.InMemoryApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.InMemoryCohortRepository;
import com.careerfit.coupon.repository.InMemoryCouponRepository;
import com.careerfit.coupon.service.CouponService;
import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CourseCategory;
import com.careerfit.course.repository.InMemoryCourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.global.lock.KeyedLocks;
import com.careerfit.global.mail.LoggingMailer;
import com.careerfit.member.repository.InMemoryMemberRepository;
import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.payment.dto.PaymentConfirmRequest;
import com.careerfit.payment.dto.PaymentReadyResponse;
import com.careerfit.payment.dto.PaymentResponse;
import com.careerfit.payment.gateway.PaymentGatewayException;
import com.careerfit.payment.repository.InMemoryPaymentRepository;
import com.careerfit.support.FakePaymentGateway;
import com.careerfit.support.MutableClock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 결제 준비·승인 규칙 테스트. 가짜 PG와 메모리 저장소, 시간을 움직일 수 있는 시계로 서비스만 떼어 확인한다.
 */
class PaymentServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);
    private static final long PRICE = 1_000_000L;
    private static final long MEMBER = 1L;

    private final MutableClock clock = new MutableClock(NOW, ZoneId.of("Asia/Seoul"));
    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryCohortRepository cohorts = new InMemoryCohortRepository();
    private final InMemoryPaymentRepository payments = new InMemoryPaymentRepository();
    private final FakePaymentGateway gateway = new FakePaymentGateway();
    private final InMemoryCouponRepository coupons = new InMemoryCouponRepository();
    private InMemoryApplicationRepository applications = new InMemoryApplicationRepository();
    private PaymentService service;
    private long courseId;

    @BeforeEach
    void setUp() {
        courseId = courses.save(Course.register("백엔드 부트캠프", CourseCategory.BACKEND, "요약", "리드", "설명",
                List.of(), List.of(), List.of(), "대상", List.of(), true)).getId();
        service = newService();
    }

    private PaymentService newService() {
        return new PaymentService(payments, applications, cohorts, courses, new InMemoryMemberRepository(), gateway,
                new PaymentNotifier(new LoggingMailer()), new CouponService(coupons, clock), new KeyedLocks(), clock);
    }

    private long cohort(int capacity) {
        return cohorts.save(Cohort.register(courseId, 12, LocalDateTime.of(2026, 12, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59), LocalDate.of(2027, 1, 4), LocalDate.of(2027, 6, 25),
                capacity, 1, PRICE)).getId();
    }

    /** 합격(ACCEPTED)한 지원서. 결제 기한은 지금부터 72시간 뒤 */
    private long acceptedApplication(long memberId, long cohortId) {
        CohortApplication submitted = applications.save(CohortApplication.submit(memberId, cohortId,
                new ApplicationAnswers("지원 동기", null, null), NOW));
        return applications.update(submitted.accept(NOW)).getId();
    }

    private int reservedCount(long cohortId) {
        return cohorts.findById(cohortId).orElseThrow().getReservedCount();
    }

    private PaymentResponse confirm(PaymentReadyResponse ready, String paymentKey) {
        return service.confirm(MEMBER, new PaymentConfirmRequest(paymentKey, ready.orderId(), ready.amount()));
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(expected);
    }

    private void cancelCohort(long cohortId) {
        Cohort cohort = cohorts.findById(cohortId).orElseThrow();
        cohorts.updateStatusIf(cohort.changeStatus(CohortStatus.RECRUITING).cancel(), CohortStatus.SCHEDULED);
    }

    // ---- 폐강된 기수 (FR-EXT-04) ----

    @Test
    void 폐강된_기수는_결제를_준비할_수_없다() {
        long cohortId = cohort(30);
        long applicationId = acceptedApplication(MEMBER, cohortId);
        cancelCohort(cohortId);

        assertError(() -> service.prepare(MEMBER, applicationId), ErrorCode.COHORT_CANCELED);
        assertThat(reservedCount(cohortId)).isZero();
    }

    @Test
    void 결제창을_연_사이에_폐강되면_PG를_부르지_않고_결제를_실패로_돌리고_자리를_반환한다() {
        long cohortId = cohort(30);
        long applicationId = acceptedApplication(MEMBER, cohortId);
        PaymentReadyResponse ready = service.prepare(MEMBER, applicationId);
        cancelCohort(cohortId);

        assertError(() -> confirm(ready, "pay-key"), ErrorCode.COHORT_CANCELED);

        assertThat(gateway.confirmCalls()).isEmpty();
        assertThat(payments.findByOrderId(ready.orderId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(reservedCount(cohortId)).isZero();
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.ACCEPTED);
    }

    // ---- 결제 준비 ----

    @Test
    void 결제를_준비하면_기수_가격으로_READY_결제가_생기고_자리를_하나_잡는다() {
        long cohortId = cohort(30);
        long applicationId = acceptedApplication(MEMBER, cohortId);

        PaymentReadyResponse ready = service.prepare(MEMBER, applicationId);

        assertThat(ready.amount()).isEqualTo(PRICE);
        assertThat(ready.orderId()).startsWith("CF-");
        assertThat(ready.orderName()).isEqualTo("백엔드 부트캠프 12기");
        assertThat(ready.reservedUntil()).isEqualTo(NOW.plusMinutes(10));
        assertThat(payments.findByOrderId(ready.orderId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.READY);
        assertThat(reservedCount(cohortId)).isEqualTo(1);
    }

    @Test
    void 합격하지_않은_지원서는_결제할_수_없다() {
        long cohortId = cohort(30);
        long applicationId = applications.save(CohortApplication.submit(MEMBER, cohortId,
                new ApplicationAnswers("지원 동기", null, null), NOW)).getId();

        assertError(() -> service.prepare(MEMBER, applicationId), ErrorCode.INVALID_APPLICATION_STATUS);
        assertThat(reservedCount(cohortId)).isZero();
    }

    @Test
    void 남의_지원서는_결제할_수_없다() {
        long applicationId = acceptedApplication(MEMBER, cohort(30));

        assertError(() -> service.prepare(2L, applicationId), ErrorCode.FORBIDDEN);
    }

    @Test
    void 결제_기한이_지나면_결제할_수_없다() {
        long applicationId = acceptedApplication(MEMBER, cohort(30));
        clock.advance(Duration.ofHours(72));

        assertError(() -> service.prepare(MEMBER, applicationId), ErrorCode.PAYMENT_DEADLINE_PASSED);
    }

    @Test
    void 자리가_없으면_COHORT_FULL이고_지원서는_합격_상태로_남는다() {
        long cohortId = cohort(1);
        service.prepare(2L, acceptedApplication(2L, cohortId)); // 다른 사람이 마지막 자리를 잡았다
        long applicationId = acceptedApplication(MEMBER, cohortId);

        assertError(() -> service.prepare(MEMBER, applicationId), ErrorCode.COHORT_FULL);
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.ACCEPTED);
    }

    @Test
    void 결제창을_닫고_다시_준비하면_자리를_더_잡지_않고_새_주문으로_넘긴다() {
        long cohortId = cohort(30);
        long applicationId = acceptedApplication(MEMBER, cohortId);

        PaymentReadyResponse first = service.prepare(MEMBER, applicationId);
        PaymentReadyResponse second = service.prepare(MEMBER, applicationId);

        assertThat(second.orderId()).isNotEqualTo(first.orderId());
        assertThat(reservedCount(cohortId)).isEqualTo(1);
        assertThat(payments.findByOrderId(first.orderId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void 선점이_만료된_뒤_다시_준비하면_이전_결제는_EXPIRED가_되고_자리는_하나만_남는다() {
        long cohortId = cohort(30);
        long applicationId = acceptedApplication(MEMBER, cohortId);
        PaymentReadyResponse first = service.prepare(MEMBER, applicationId);
        clock.advance(Duration.ofMinutes(10));

        service.prepare(MEMBER, applicationId);

        assertThat(payments.findByOrderId(first.orderId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.EXPIRED);
        assertThat(reservedCount(cohortId)).isEqualTo(1);
    }

    @Test
    void 여러_명이_동시에_결제를_시작해도_정원을_넘지_않는다() throws Exception {
        int capacity = 3;
        int people = 20;
        long cohortId = cohort(capacity);
        List<Long> applicationIds = new ArrayList<>();
        for (long member = 1; member <= people; member++) {
            applicationIds.add(acceptedApplication(member, cohortId));
        }

        // 모든 스레드가 준비를 마친 뒤 출발 신호(start)에 맞춰 한꺼번에 결제를 시작한다.
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(people)) {
            for (int i = 0; i < people; i++) {
                long memberId = i + 1;
                long applicationId = applicationIds.get(i);
                results.add(executor.submit(() -> {
                    start.await();
                    try {
                        service.prepare(memberId, applicationId);
                        return true;
                    } catch (BusinessException e) {
                        assertThat(e.errorCode()).isEqualTo(ErrorCode.COHORT_FULL);
                        return false;
                    }
                }));
            }
            start.countDown();

            int succeeded = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) {
                    succeeded++;
                }
            }
            assertThat(succeeded).isEqualTo(capacity);
        }
        assertThat(reservedCount(cohortId)).isEqualTo(capacity);
    }

    // ---- 결제 승인 ----

    @Test
    void 승인하면_결제는_DONE_지원서는_CONFIRMED가_되고_자리는_그대로다() {
        long cohortId = cohort(30);
        long applicationId = acceptedApplication(MEMBER, cohortId);
        PaymentReadyResponse ready = service.prepare(MEMBER, applicationId);

        PaymentResponse result = confirm(ready, "pay-key");

        assertThat(result.status()).isEqualTo("DONE");
        assertThat(result.applicationStatus()).isEqualTo("CONFIRMED");
        assertThat(result.method()).isEqualTo("카드");
        assertThat(result.approvedAt()).isEqualTo(FakePaymentGateway.APPROVED_AT);
        assertThat(gateway.confirmCalls()).containsExactly(
                new FakePaymentGateway.ConfirmCall("pay-key", ready.orderId(), PRICE));
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.CONFIRMED);
        assertThat(reservedCount(cohortId)).isEqualTo(1);
    }

    @Test
    void 금액이_다르면_PG를_부르지_않고_거절한다() {
        PaymentReadyResponse ready = service.prepare(MEMBER, acceptedApplication(MEMBER, cohort(30)));

        assertError(() -> service.confirm(MEMBER, new PaymentConfirmRequest("pay-key", ready.orderId(), 100L)),
                ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        assertThat(gateway.confirmCalls()).isEmpty();
        assertThat(payments.findByOrderId(ready.orderId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.READY);
    }

    @Test
    void 같은_승인_요청이_다시_와도_PG는_한_번만_부르고_같은_결과를_준다() {
        PaymentReadyResponse ready = service.prepare(MEMBER, acceptedApplication(MEMBER, cohort(30)));

        PaymentResponse first = confirm(ready, "pay-key");
        PaymentResponse second = confirm(ready, "pay-key");

        assertThat(second).isEqualTo(first);
        assertThat(gateway.confirmCalls()).hasSize(1);
    }

    @Test
    void 동시에_같은_승인_요청이_와도_PG는_한_번만_부른다() throws Exception {
        PaymentReadyResponse ready = service.prepare(MEMBER, acceptedApplication(MEMBER, cohort(30)));
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(5)) {
            List<Future<PaymentResponse>> results = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return confirm(ready, "pay-key");
                }));
            }
            start.countDown();
            for (Future<PaymentResponse> result : results) {
                assertThat(result.get().status()).isEqualTo("DONE");
            }
        }
        assertThat(gateway.confirmCalls()).hasSize(1);
    }

    @Test
    void 이미_승인된_결제에_다른_결제_키로_요청하면_PAYMENT_ALREADY_PROCESSED() {
        PaymentReadyResponse ready = service.prepare(MEMBER, acceptedApplication(MEMBER, cohort(30)));
        confirm(ready, "pay-key");

        assertError(() -> confirm(ready, "other-key"), ErrorCode.PAYMENT_ALREADY_PROCESSED);
    }

    @Test
    void 선점_10분이_지나면_승인하지_않고_자리를_반환한다() {
        long cohortId = cohort(30);
        PaymentReadyResponse ready = service.prepare(MEMBER, acceptedApplication(MEMBER, cohortId));
        clock.advance(Duration.ofMinutes(10));

        assertError(() -> confirm(ready, "pay-key"), ErrorCode.PAYMENT_RESERVATION_EXPIRED);
        assertThat(gateway.confirmCalls()).isEmpty();
        assertThat(payments.findByOrderId(ready.orderId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.EXPIRED);
        assertThat(reservedCount(cohortId)).isZero();
    }

    @Test
    void PG가_거절하면_결제는_FAILED가_되고_자리를_반환한다() {
        long cohortId = cohort(30);
        long applicationId = acceptedApplication(MEMBER, cohortId);
        PaymentReadyResponse ready = service.prepare(MEMBER, applicationId);
        gateway.failNextConfirm(new PaymentGatewayException("REJECT_CARD_COMPANY", "카드사에서 거절했습니다.", false));

        assertThatThrownBy(() -> confirm(ready, "pay-key"))
                .isInstanceOf(BusinessException.class)
                .hasMessage("카드사에서 거절했습니다.");
        Payment payment = payments.findByOrderId(ready.orderId()).orElseThrow();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment.getFailReason()).isEqualTo("카드사에서 거절했습니다.");
        assertThat(reservedCount(cohortId)).isZero();
        assertThat(gateway.cancelCalls()).isEmpty(); // 확실히 거절됐으므로 취소할 필요가 없다
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.ACCEPTED); // 기한 안에 다시 결제할 수 있다
    }

    @Test
    void PG_응답을_받지_못하면_혹시_모를_승인을_취소해_두고_자리를_반환한다() {
        long cohortId = cohort(30);
        PaymentReadyResponse ready = service.prepare(MEMBER, acceptedApplication(MEMBER, cohortId));
        gateway.failNextConfirm(new PaymentGatewayException("NETWORK_ERROR", "결제사와 통신하지 못했습니다.", true));

        assertError(() -> confirm(ready, "pay-key"), ErrorCode.PAYMENT_FAILED);
        assertThat(gateway.cancelCalls()).extracting(FakePaymentGateway.CancelCall::paymentKey)
                .containsExactly("pay-key");
        assertThat(reservedCount(cohortId)).isZero();
    }

    @Test
    void PG_승인_후_저장에_실패하면_PG_결제를_취소하고_되돌린다() {
        // 수강 확정(CONFIRMED) 저장만 실패하는 저장소로 바꿔 끼운다.
        applications = new InMemoryApplicationRepository() {
            @Override
            public boolean updateIfStatus(CohortApplication application, ApplicationStatus expected) {
                if (application.getStatus() == ApplicationStatus.CONFIRMED) {
                    throw new IllegalStateException("저장 실패 (테스트)");
                }
                return super.updateIfStatus(application, expected);
            }
        };
        service = newService();
        long cohortId = cohort(30);
        long applicationId = acceptedApplication(MEMBER, cohortId);
        PaymentReadyResponse ready = service.prepare(MEMBER, applicationId);

        assertError(() -> confirm(ready, "pay-key"), ErrorCode.PAYMENT_FAILED);

        assertThat(gateway.cancelCalls()).containsExactly(
                new FakePaymentGateway.CancelCall("pay-key", "결제 처리 중 서버 오류", null, null));
        assertThat(payments.findByOrderId(ready.orderId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.CANCELED); // PG에서 승인됐다가 취소됐다
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.ACCEPTED);
        assertThat(reservedCount(cohortId)).isZero();
    }

    @Test
    void 없는_주문_번호면_NOT_FOUND_남의_결제면_FORBIDDEN() {
        PaymentReadyResponse ready = service.prepare(MEMBER, acceptedApplication(MEMBER, cohort(30)));

        assertError(() -> service.confirm(MEMBER, new PaymentConfirmRequest("pay-key", "CF-none", PRICE)),
                ErrorCode.NOT_FOUND);
        assertError(() -> service.confirm(2L, new PaymentConfirmRequest("pay-key", ready.orderId(), PRICE)),
                ErrorCode.FORBIDDEN);
    }

    // ---- 선점 만료 (스케줄러) ----

    @Test
    void 선점_10분이_지난_결제는_만료되고_자리가_반환된다() {
        long cohortId = cohort(30);
        PaymentReadyResponse ready = service.prepare(MEMBER, acceptedApplication(MEMBER, cohortId));

        clock.advance(Duration.ofMinutes(10).minusSeconds(1));
        assertThat(service.expireReservations()).isZero();

        clock.advance(Duration.ofSeconds(1));
        assertThat(service.expireReservations()).isEqualTo(1);
        assertThat(service.expireReservations()).isZero(); // 두 번 반환하지 않는다
        assertThat(payments.findByOrderId(ready.orderId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.EXPIRED);
        assertThat(reservedCount(cohortId)).isZero();
    }

    @Test
    void 자리가_꽉_찼어도_만료된_선점이_있으면_정리하고_자리를_잡는다() {
        long cohortId = cohort(1);
        service.prepare(2L, acceptedApplication(2L, cohortId)); // 다른 사람이 잡고 결제하지 않았다
        clock.advance(Duration.ofMinutes(10)); // 서버가 잠들어 스케줄러가 돌지 못한 상황
        long applicationId = acceptedApplication(MEMBER, cohortId);

        PaymentReadyResponse ready = service.prepare(MEMBER, applicationId);

        assertThat(ready.amount()).isEqualTo(PRICE);
        assertThat(reservedCount(cohortId)).isEqualTo(1);
    }

    @Test
    void 승인하는_사이에_선점이_만료되면_PG_결제를_취소하고_자리는_한_번만_반환한다() {
        long cohortId = cohort(30);
        PaymentReadyResponse ready = service.prepare(MEMBER, acceptedApplication(MEMBER, cohortId));
        // 토스가 승인하는 동안 10분이 지나 스케줄러가 선점을 만료시킨 상황
        gateway.onConfirm(() -> {
            clock.advance(Duration.ofMinutes(10));
            service.expireReservations();
        });

        assertError(() -> confirm(ready, "pay-key"), ErrorCode.PAYMENT_RESERVATION_EXPIRED);

        assertThat(gateway.cancelCalls()).extracting(FakePaymentGateway.CancelCall::paymentKey)
                .containsExactly("pay-key");
        assertThat(payments.findByOrderId(ready.orderId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.EXPIRED);
        assertThat(reservedCount(cohortId)).isZero();
    }

    @Test
    void 승인하는_사이에_지원서가_만료되면_PG_결제를_취소하고_자리를_반환한다() {
        long cohortId = cohort(30);
        long applicationId = acceptedApplication(MEMBER, cohortId);
        PaymentReadyResponse ready = service.prepare(MEMBER, applicationId);
        gateway.onConfirm(() -> {
            CohortApplication accepted = applications.findById(applicationId).orElseThrow();
            applications.updateIfStatus(accepted.expire(NOW), ApplicationStatus.ACCEPTED);
        });

        assertError(() -> confirm(ready, "pay-key"), ErrorCode.PAYMENT_FAILED);

        assertThat(gateway.cancelCalls()).hasSize(1);
        assertThat(payments.findByOrderId(ready.orderId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.CANCELED);
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.EXPIRED);
        assertThat(reservedCount(cohortId)).isZero();
    }
}
