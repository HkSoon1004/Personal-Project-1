package com.careerfit.refund.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.application.domain.ApplicationAnswers;
import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.InMemoryApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.InMemoryCohortRepository;
import com.careerfit.coupon.domain.Coupon;
import com.careerfit.coupon.domain.DiscountType;
import com.careerfit.coupon.repository.InMemoryCouponRepository;
import com.careerfit.coupon.service.CouponService;
import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CourseCategory;
import com.careerfit.course.repository.InMemoryCourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.global.lock.KeyedLocks;
import com.careerfit.member.domain.Member;
import com.careerfit.member.repository.InMemoryMemberRepository;
import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.payment.gateway.PaymentGatewayException;
import com.careerfit.payment.repository.InMemoryPaymentRepository;
import com.careerfit.payment.service.PaymentNotifier;
import com.careerfit.refund.domain.Refund;
import com.careerfit.refund.domain.RefundPolicy;
import com.careerfit.refund.domain.RefundStatus;
import com.careerfit.refund.dto.MyPaymentResponse;
import com.careerfit.refund.dto.RefundRequest;
import com.careerfit.refund.repository.InMemoryRefundRepository;
import com.careerfit.support.FakePaymentGateway;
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
 * 환불 요청과 결제·환불 내역. 결제가 끝난(DONE) 상태에서 시작한다.
 * 기수: 2027-01-04 개강 ~ 2027-01-15 종강 (12일), 1,200,000원. 지금은 2026-12-03 (개강 전).
 */
class RefundServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);
    private static final LocalDate START = LocalDate.of(2027, 1, 4);
    private static final long PRICE = 1_200_000L;

    private final MutableClock clock = new MutableClock(NOW, ZoneId.of("Asia/Seoul"));
    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryCohortRepository cohorts = new InMemoryCohortRepository();
    private final InMemoryApplicationRepository applications = new InMemoryApplicationRepository();
    private final InMemoryPaymentRepository payments = new InMemoryPaymentRepository();
    private final InMemoryRefundRepository refunds = new InMemoryRefundRepository();
    private final InMemoryCouponRepository coupons = new InMemoryCouponRepository();
    private final InMemoryMemberRepository members = new InMemoryMemberRepository();
    private final FakePaymentGateway gateway = new FakePaymentGateway();
    private final List<String> sentSubjects = new ArrayList<>();
    private RefundService service;
    private long memberId;
    private long cohortId;
    private long applicationId;
    private long paymentId;

    @BeforeEach
    void setUp() {
        long courseId = courses.save(Course.register("백엔드 부트캠프", CourseCategory.BACKEND, "요약", "리드", "설명",
                List.of(), List.of(), List.of(), "대상", List.of(), true)).getId();
        cohortId = cohorts.save(Cohort.register(courseId, 12, LocalDateTime.of(2026, 12, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59), START, LocalDate.of(2027, 1, 15), 30, 1, PRICE)).getId();
        memberId = members.save(Member.signUp("user01", "user01@example.com", "hash", "김서연",
                "01012345678", "06236", "서울시 강남구", null, NOW)).getId();

        // 지원 → 합격 → 결제 완료(자리 1개 확정)
        CohortApplication submitted = applications.save(CohortApplication.submit(memberId, cohortId,
                new ApplicationAnswers("지원 동기", null, null), NOW));
        CohortApplication confirmed = submitted.accept(NOW).confirm(NOW);
        applications.update(confirmed);
        applicationId = confirmed.getId();
        cohorts.reserveSeat(cohortId);
        paymentId = payments.save(Payment.ready(applicationId, "CF-order", PRICE, NOW)
                .approve("pay-key", "카드", NOW, NOW)).getId();

        service = new RefundService(payments, refunds, applications, cohorts, courses, members, gateway,
                new PaymentNotifier((to, subject, body) -> sentSubjects.add(subject)), new RefundPolicy(),
                new CouponService(coupons, clock), new KeyedLocks(), clock);
    }

    private MyPaymentResponse refund() {
        return service.refund(memberId, paymentId, new RefundRequest(null));
    }

    private int reservedCount() {
        return cohorts.findById(cohortId).orElseThrow().getReservedCount();
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(expected);
    }

    @Test
    void 개강_전에_환불하면_전액_취소되고_지원서는_환불_완료_자리는_반환된다() {
        MyPaymentResponse result = refund();

        assertThat(gateway.cancelCalls()).containsExactly(
                new FakePaymentGateway.CancelCall("pay-key", "회원 요청", null, "refund-CF-order-1")); // 전액 취소는 금액을 보내지 않는다
        assertThat(result.status()).isEqualTo("CANCELED");
        assertThat(result.refund().amount()).isEqualTo(PRICE);
        assertThat(result.refund().status()).isEqualTo("DONE");
        assertThat(payments.findById(paymentId).orElseThrow().getStatus()).isEqualTo(PaymentStatus.CANCELED);
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.REFUNDED);
        assertThat(reservedCount()).isZero();
        assertThat(sentSubjects).containsExactly("[커리어핏] 백엔드 부트캠프 12기 환불 완료 안내");
    }

    @Test
    void 개강_후_1_3_경과_전이면_3분의2만_부분_취소한다() {
        clock.advance(Duration.between(NOW, START.atTime(9, 0))); // 개강일 당일

        MyPaymentResponse result = service.refund(memberId, paymentId, new RefundRequest("개인 사정"));

        assertThat(gateway.cancelCalls()).containsExactly(
                new FakePaymentGateway.CancelCall("pay-key", "개인 사정", 800_000L, "refund-CF-order-1"));
        assertThat(result.status()).isEqualTo("PARTIAL_CANCELED");
        assertThat(result.refund().amount()).isEqualTo(800_000L);
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.REFUNDED);
        assertThat(reservedCount()).isZero();
    }

    @Test
    void 교육_기간_1_2이_지나면_PG를_부르지_않고_REFUND_NOT_ALLOWED() {
        clock.advance(Duration.between(NOW, START.plusDays(5).atTime(9, 0))); // 6일째 = 정확히 1/2

        assertError(this::refund, ErrorCode.REFUND_NOT_ALLOWED);
        assertThat(gateway.cancelCalls()).isEmpty();
        assertThat(payments.findById(paymentId).orElseThrow().getStatus()).isEqualTo(PaymentStatus.DONE);
    }

    @Test
    void 이미_환불한_결제는_다시_환불할_수_없다() {
        refund();

        assertError(this::refund, ErrorCode.PAYMENT_ALREADY_PROCESSED);
        assertThat(gateway.cancelCalls()).hasSize(1);
    }

    // ---- 환불 재시도 (FR-RFD-05) ----

    private static final PaymentGatewayException PG_DOWN =
            new PaymentGatewayException("PROVIDER_ERROR", "일시적인 오류입니다.", true);

    private Refund latestRefund() {
        return refunds.findByPaymentId(paymentId).getFirst();
    }

    @Test
    void PG_취소가_실패해도_오류가_아니라_환불_처리_중으로_응답하고_결제와_지원서는_그대로다() {
        gateway.failNextCancel(PG_DOWN);

        MyPaymentResponse result = refund();

        assertThat(result.status()).isEqualTo("DONE");
        assertThat(result.refund().status()).isEqualTo("FAILED");
        assertThat(result.refund().needsAction()).isFalse();
        assertThat(result.refundableAmount()).isNull(); // 처리 중이라 환불 버튼을 보여 주지 않는다
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.CONFIRMED);
        assertThat(reservedCount()).isEqualTo(1);
    }

    @Test
    void 처리_중인_환불이_있으면_회원이_다시_요청할_수_없다() {
        gateway.failNextCancel(PG_DOWN);
        refund();

        assertError(this::refund, ErrorCode.REFUND_IN_PROGRESS);
        assertThat(gateway.cancelCalls()).hasSize(1);
    }

    @Test
    void 실패하고_5분이_지나야_자동으로_다시_시도하고_같은_멱등_키로_보낸다() {
        gateway.failNextCancel(PG_DOWN);
        refund();

        clock.advance(Duration.ofMinutes(4).plusSeconds(59));
        assertThat(service.retryFailedRefunds()).isZero();

        clock.advance(Duration.ofSeconds(1)); // 정확히 5분
        assertThat(service.retryFailedRefunds()).isEqualTo(1);

        assertThat(gateway.cancelCalls()).extracting(FakePaymentGateway.CancelCall::idempotencyKey)
                .containsExactly("refund-CF-order-1", "refund-CF-order-1");
        assertThat(latestRefund().getStatus()).isEqualTo(RefundStatus.DONE);
        assertThat(latestRefund().getRetryCount()).isEqualTo(1);
        assertThat(payments.findById(paymentId).orElseThrow().getStatus()).isEqualTo(PaymentStatus.CANCELED);
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.REFUNDED);
        assertThat(reservedCount()).isZero();
        assertThat(sentSubjects).containsExactly("[커리어핏] 백엔드 부트캠프 12기 환불 완료 안내");
    }

    @Test
    void 자동_재시도_3번이_모두_실패하면_더_시도하지_않고_관리자_처리_필요로_남는다() {
        gateway.failNextCancels(4, PG_DOWN); // 처음 요청 + 재시도 3번
        refund();

        for (int i = 0; i < 3; i++) {
            clock.advance(Refund.RETRY_INTERVAL);
            assertThat(service.retryFailedRefunds()).isEqualTo(1);
        }
        clock.advance(Duration.ofHours(1));
        assertThat(service.retryFailedRefunds()).isZero();

        assertThat(gateway.cancelCalls()).hasSize(4);
        assertThat(latestRefund().getRetryCount()).isEqualTo(3);
        assertThat(latestRefund().needsManualAction()).isTrue();
        assertThat(service.getMyPayments(memberId).getFirst().refund().needsAction()).isTrue();
        assertThat(payments.findById(paymentId).orElseThrow().getStatus()).isEqualTo(PaymentStatus.DONE);
    }

    @Test
    void 관리자가_다시_시도하면_자동_재시도_횟수와_관계없이_환불한다() {
        gateway.failNextCancels(4, PG_DOWN);
        refund();
        for (int i = 0; i < 3; i++) {
            clock.advance(Refund.RETRY_INTERVAL);
            service.retryFailedRefunds();
        }

        long refundedPaymentId = service.retryByAdmin(latestRefund().getId());

        assertThat(refundedPaymentId).isEqualTo(paymentId);
        assertThat(latestRefund().getStatus()).isEqualTo(RefundStatus.DONE);
        assertThat(latestRefund().getRetryCount()).isEqualTo(4);
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.REFUNDED);
    }

    @Test
    void 관리자는_실패한_환불만_다시_시도할_수_있다() {
        refund(); // 성공한 환불

        assertError(() -> service.retryByAdmin(latestRefund().getId()), ErrorCode.PAYMENT_ALREADY_PROCESSED);
        assertError(() -> service.retryByAdmin(9999), ErrorCode.NOT_FOUND);
    }

    @Test
    void 다시_시도할_때는_처음_요청한_환불액을_쓴다_그사이_환불_규정_구간이_바뀌어도() {
        clock.advance(Duration.between(NOW, START.atTime(9, 0))); // 개강일: 2/3 환불 (800,000원)
        gateway.failNextCancel(PG_DOWN);
        service.refund(memberId, paymentId, new RefundRequest("개인 사정"));

        clock.advance(Duration.ofDays(4)); // 5일째: 1/3이 지나 지금 요청하면 1/2
        service.retryFailedRefunds();

        assertThat(gateway.cancelCalls()).extracting(FakePaymentGateway.CancelCall::cancelAmount)
                .containsExactly(800_000L, 800_000L);
        assertThat(latestRefund().getAmount()).isEqualTo(800_000L);
        assertThat(payments.findById(paymentId).orElseThrow().getStatus()).isEqualTo(PaymentStatus.PARTIAL_CANCELED);
    }

    // ---- 폐강 환불 (FR-EXT-04) ----

    private void cancelCohort() {
        Cohort cohort = cohorts.findById(cohortId).orElseThrow();
        cohorts.updateStatusIf(cohort.changeStatus(CohortStatus.RECRUITING).cancel(), CohortStatus.SCHEDULED);
    }

    @Test
    void 폐강_환불은_개강_후라도_결제액_전액을_사유_폐강으로_돌려준다() {
        clock.advance(Duration.between(NOW, START.plusDays(8).atTime(9, 0))); // 1/2이 지나 회원 환불은 불가한 시점
        cancelCohort();

        assertThat(service.refundForCanceledCohort(applicationId)).isTrue();

        assertThat(gateway.cancelCalls()).containsExactly(
                new FakePaymentGateway.CancelCall("pay-key", "폐강", null, "refund-CF-order-1"));
        assertThat(latestRefund().getAmount()).isEqualTo(PRICE);
        assertThat(payments.findById(paymentId).orElseThrow().getStatus()).isEqualTo(PaymentStatus.CANCELED);
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.REFUNDED);
    }

    @Test
    void 폐강_환불은_이미_환불했거나_처리_중이면_하지_않는다() {
        cancelCohort();
        gateway.failNextCancel(PG_DOWN);
        service.refundForCanceledCohort(applicationId); // 실패 → 처리 중

        assertThat(service.refundForCanceledCohort(applicationId)).isFalse();
        assertThat(gateway.cancelCalls()).hasSize(1);
    }

    @Test
    void 남의_결제는_환불할_수_없고_없는_결제는_404() {
        assertError(() -> service.refund(memberId + 1, paymentId, new RefundRequest(null)), ErrorCode.FORBIDDEN);
        assertError(() -> service.refund(memberId, 9999, new RefundRequest(null)), ErrorCode.NOT_FOUND);
    }

    // ---- 결제·환불 내역 ----

    @Test
    void 내역에는_승인된_결제만_나오고_결제_완료_건은_지금_환불하면_얼마인지_보여_준다() {
        // 실패한 결제 시도는 내역에 나오지 않는다
        payments.save(Payment.ready(applicationId, "CF-failed", PRICE, NOW).fail("카드 거절", NOW));

        List<MyPaymentResponse> mine = service.getMyPayments(memberId);

        assertThat(mine).hasSize(1);
        MyPaymentResponse payment = mine.getFirst();
        assertThat(payment.orderName()).isEqualTo("백엔드 부트캠프 12기");
        assertThat(payment.status()).isEqualTo("DONE");
        assertThat(payment.refundableAmount()).isEqualTo(PRICE);
        assertThat(payment.refundRule()).isEqualTo("개강 전 · 결제액 전액 환불");
        assertThat(payment.refund()).isNull();
    }

    @Test
    void 환불한_결제는_내역에_환불_기록과_함께_나오고_환불_가능_금액은_없다() {
        refund();

        MyPaymentResponse payment = service.getMyPayments(memberId).getFirst();

        assertThat(payment.status()).isEqualTo("CANCELED");
        assertThat(payment.refundableAmount()).isNull();
        assertThat(payment.refund().amount()).isEqualTo(PRICE);
        assertThat(payment.refund().refundedAt()).isEqualTo(NOW);
    }

    @Test
    void 환불_사유가_너무_길면_INVALID_INPUT() {
        assertError(() -> new RefundRequest("가".repeat(256)), ErrorCode.INVALID_INPUT);
    }
    // ---- 쿠폰 복원 (FR-EXT-03, 2026-12-07 결정: 전액 환불만 복원) ----

    private long couponUsedByThisPayment() {
        Coupon coupon = coupons.save(Coupon.create("WELCOME10", "10% 할인", DiscountType.RATE, 10,
                NOW.minusDays(1), NOW.plusDays(90), 100, NOW));
        coupons.claim(coupon, memberId, paymentId, NOW);
        return coupon.getId();
    }

    @Test
    void 전액_환불하면_쿠폰이_복원된다() {
        long couponId = couponUsedByThisPayment();

        refund();

        assertThat(coupons.hasActiveUse(couponId, memberId)).isFalse();
    }

    @Test
    void 부분_환불은_쿠폰을_복원하지_않는다() {
        long couponId = couponUsedByThisPayment();
        clock.advance(Duration.between(NOW, START.atTime(9, 0))); // 개강일 당일: 2/3 환불

        refund();

        assertThat(coupons.hasActiveUse(couponId, memberId)).isTrue();
    }

    @Test
    void PG_환불이_실패하면_쿠폰은_아직_복원하지_않는다() {
        long couponId = couponUsedByThisPayment();
        gateway.failNextCancel(PG_DOWN);

        refund();

        assertThat(coupons.hasActiveUse(couponId, memberId)).isTrue();
    }
}
