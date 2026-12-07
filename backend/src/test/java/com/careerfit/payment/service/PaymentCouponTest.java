package com.careerfit.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.application.domain.ApplicationAnswers;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.InMemoryApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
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
import com.careerfit.global.mail.LoggingMailer;
import com.careerfit.member.repository.InMemoryMemberRepository;
import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.payment.dto.PaymentConfirmRequest;
import com.careerfit.payment.dto.PaymentPrepareRequest;
import com.careerfit.payment.dto.PaymentQuoteResponse;
import com.careerfit.payment.dto.PaymentReadyResponse;
import com.careerfit.payment.gateway.PaymentGatewayException;
import com.careerfit.payment.repository.InMemoryPaymentRepository;
import com.careerfit.support.FakePaymentGateway;
import com.careerfit.support.MutableClock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 결제와 얼리버드·쿠폰 (FR-EXT-02, 03).
 * 기수: 정가 1,000,000원, 얼리버드 900,000원(2026-12-05 00:00 마감). 지금은 2026-12-03 10:00 (얼리버드 기간).
 */
class PaymentCouponTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);
    private static final LocalDateTime EARLY_BIRD_END = LocalDateTime.of(2026, 12, 5, 0, 0);
    private static final long PRICE = 1_000_000L;
    private static final long EARLY_BIRD_PRICE = 900_000L;
    private static final long MEMBER = 1L;

    private final MutableClock clock = new MutableClock(NOW, ZoneId.of("Asia/Seoul"));
    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryCohortRepository cohorts = new InMemoryCohortRepository();
    private final InMemoryPaymentRepository payments = new InMemoryPaymentRepository();
    private final InMemoryApplicationRepository applications = new InMemoryApplicationRepository();
    private final InMemoryCouponRepository coupons = new InMemoryCouponRepository();
    private final FakePaymentGateway gateway = new FakePaymentGateway();
    private PaymentService service;
    private long cohortId;

    @BeforeEach
    void setUp() {
        long courseId = courses.save(Course.register("백엔드 부트캠프", CourseCategory.BACKEND, "요약", "리드", "설명",
                List.of(), List.of(), List.of(), "대상", List.of(), true)).getId();
        cohortId = cohorts.save(Cohort.register(courseId, 12, LocalDateTime.of(2026, 12, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59), LocalDate.of(2027, 1, 4), LocalDate.of(2027, 6, 25),
                30, 1, PRICE, EARLY_BIRD_PRICE, EARLY_BIRD_END)).getId();
        service = new PaymentService(payments, applications, cohorts, courses, new InMemoryMemberRepository(),
                gateway, new PaymentNotifier(new LoggingMailer()), new CouponService(coupons, clock),
                new KeyedLocks(), clock);
    }

    /** 10% 쿠폰 (총 수량 quantity장) */
    private Coupon coupon(int quantity) {
        return coupons.save(Coupon.create("WELCOME10", "신규 회원 10% 할인", DiscountType.RATE, 10,
                NOW.minusDays(1), NOW.plusDays(30), quantity, NOW));
    }

    private long acceptedApplication(long memberId) {
        CohortApplication submitted = applications.save(CohortApplication.submit(memberId, cohortId,
                new ApplicationAnswers("지원 동기", null, null), NOW));
        return applications.update(submitted.accept(NOW)).getId();
    }

    private PaymentReadyResponse prepareWithCoupon(long memberId, long applicationId) {
        return service.prepare(memberId, applicationId, new PaymentPrepareRequest("welcome10"));
    }

    private void confirm(long memberId, PaymentReadyResponse ready) {
        service.confirm(memberId, new PaymentConfirmRequest("pay-" + ready.orderId(), ready.orderId(), ready.amount()));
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

    // ---- 얼리버드 ----

    @Test
    void 얼리버드_기간에_결제를_준비하면_얼리버드_가격으로_결제한다() {
        PaymentReadyResponse ready = service.prepare(MEMBER, acceptedApplication(MEMBER));

        assertThat(ready.amount()).isEqualTo(EARLY_BIRD_PRICE);
    }

    @Test
    void 얼리버드가_끝난_뒤에_결제를_준비하면_정가로_결제한다() {
        long applicationId = acceptedApplication(MEMBER);
        clock.advance(Duration.between(NOW, EARLY_BIRD_END));

        assertThat(service.prepare(MEMBER, applicationId).amount()).isEqualTo(PRICE);
    }

    @Test
    void 얼리버드_기간에_준비한_결제는_마감이_지나서_승인해도_준비한_금액_그대로다() {
        clock.advance(Duration.between(NOW, EARLY_BIRD_END.minusMinutes(1)));
        PaymentReadyResponse ready = service.prepare(MEMBER, acceptedApplication(MEMBER));
        clock.advance(Duration.ofMinutes(2));

        confirm(MEMBER, ready);

        assertThat(gateway.confirmCalls()).extracting(FakePaymentGateway.ConfirmCall::amount)
                .containsExactly(EARLY_BIRD_PRICE);
    }

    // ---- 쿠폰 ----

    @Test
    void 금액_미리_보기는_얼리버드와_쿠폰_할인을_나눠_보여_주고_쿠폰을_쓰지는_않는다() {
        Coupon coupon = coupon(100);

        PaymentQuoteResponse quote = service.quote(MEMBER, acceptedApplication(MEMBER), "welcome10");

        assertThat(quote).isEqualTo(new PaymentQuoteResponse(PRICE, 100_000, EARLY_BIRD_END, "WELCOME10",
                "신규 회원 10% 할인", 90_000, 810_000));
        assertThat(coupons.countActiveUses(coupon.getId())).isZero();
    }

    @Test
    void 쿠폰을_넣어_준비하면_할인된_금액으로_결제하고_승인되면_쿠폰이_사용된다() {
        Coupon coupon = coupon(100);
        PaymentReadyResponse ready = prepareWithCoupon(MEMBER, acceptedApplication(MEMBER));

        assertThat(ready.amount()).isEqualTo(810_000);
        assertThat(coupons.countActiveUses(coupon.getId())).isZero(); // 준비만으로는 쓰지 않는다

        confirm(MEMBER, ready);

        assertThat(coupons.hasActiveUse(coupon.getId(), MEMBER)).isTrue();
        Payment payment = payments.findByOrderId(ready.orderId()).orElseThrow();
        assertThat(payment.getCouponId()).isEqualTo(coupon.getId());
        assertThat(payment.getCouponDiscount()).isEqualTo(90_000);
    }

    @Test
    void 없는_쿠폰_코드는_COUPON_NOT_AVAILABLE이고_자리를_잡지_않는다() {
        long applicationId = acceptedApplication(MEMBER);

        assertError(() -> prepareWithCoupon(MEMBER, applicationId), ErrorCode.COUPON_NOT_AVAILABLE);
        assertThat(reservedCount()).isZero();
    }

    @Test
    void 이미_쓴_쿠폰은_다른_기수_결제에_다시_쓸_수_없다() {
        coupon(100);
        confirm(MEMBER, prepareWithCoupon(MEMBER, acceptedApplication(MEMBER)));
        long courseId = courses.findAll().get(0).getId();
        long otherCohort = cohorts.save(Cohort.register(courseId, 13, LocalDateTime.of(2026, 12, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59), LocalDate.of(2027, 3, 2), LocalDate.of(2027, 8, 20),
                30, 1, PRICE)).getId();
        CohortApplication submitted = applications.save(CohortApplication.submit(MEMBER, otherCohort,
                new ApplicationAnswers("지원 동기", null, null), NOW));
        long otherApplication = applications.update(submitted.accept(NOW)).getId();

        assertThatThrownBy(() -> prepareWithCoupon(MEMBER, otherApplication))
                .isInstanceOf(BusinessException.class)
                .hasMessage("이미 사용한 쿠폰입니다.");
    }

    @Test
    void 사용_기간이_지난_쿠폰은_쓸_수_없다() {
        coupons.save(Coupon.create("ENDSOON", "곧 끝나는 쿠폰", DiscountType.FIXED, 10_000,
                NOW.minusDays(1), NOW.plusHours(1), 100, NOW));
        long applicationId = acceptedApplication(MEMBER);
        clock.advance(Duration.ofHours(2));

        assertError(() -> service.prepare(MEMBER, applicationId, new PaymentPrepareRequest("ENDSOON")),
                ErrorCode.COUPON_NOT_AVAILABLE);
    }

    @Test
    void PG가_거절하면_쿠폰이_복원되어_다시_쓸_수_있다() {
        Coupon coupon = coupon(100);
        long applicationId = acceptedApplication(MEMBER);
        gateway.failNextConfirm(new PaymentGatewayException("REJECT_CARD_COMPANY", "카드사에서 거절했습니다.", false));

        assertError(() -> confirm(MEMBER, prepareWithCoupon(MEMBER, applicationId)), ErrorCode.PAYMENT_FAILED);
        assertThat(coupons.countActiveUses(coupon.getId())).isZero();

        confirm(MEMBER, prepareWithCoupon(MEMBER, applicationId));
        assertThat(coupons.countActiveUses(coupon.getId())).isEqualTo(1);
    }

    @Test
    void 선점이_만료된_결제의_쿠폰은_사용되지_않은_채로_남는다() {
        Coupon coupon = coupon(100);
        prepareWithCoupon(MEMBER, acceptedApplication(MEMBER));
        clock.advance(Duration.ofMinutes(10));

        assertThat(service.expireReservations()).isEqualTo(1);
        assertThat(coupons.countActiveUses(coupon.getId())).isZero();
    }

    @Test
    void 결제창을_연_사이에_마지막_쿠폰이_쓰이면_PG를_부르지_않고_결제를_실패로_돌리고_자리를_반환한다() {
        coupon(1);
        PaymentReadyResponse first = prepareWithCoupon(1L, acceptedApplication(1L));
        PaymentReadyResponse second = prepareWithCoupon(2L, acceptedApplication(2L));
        confirm(1L, first);

        assertError(() -> confirm(2L, second), ErrorCode.COUPON_NOT_AVAILABLE);

        assertThat(gateway.confirmCalls()).hasSize(1);
        assertThat(payments.findByOrderId(second.orderId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.FAILED);
        assertThat(reservedCount()).isEqualTo(1);
    }

    @Test
    void 여러_명이_동시에_마지막_쿠폰으로_승인해도_한_명만_쓴다() throws Exception {
        Coupon coupon = coupon(1);
        int people = 10;
        List<PaymentReadyResponse> readies = IntStream.rangeClosed(1, people)
                .mapToObj(member -> prepareWithCoupon(member, acceptedApplication(member)))
                .toList();

        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(people)) {
            List<Future<Boolean>> results = IntStream.range(0, people)
                    .mapToObj(i -> executor.submit(() -> {
                        start.await();
                        try {
                            confirm(i + 1, readies.get(i));
                            return true;
                        } catch (BusinessException e) {
                            return false;
                        }
                    }))
                    .toList();
            start.countDown();
            long succeeded = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) {
                    succeeded++;
                }
            }
            assertThat(succeeded).isEqualTo(1);
        }
        assertThat(coupons.countActiveUses(coupon.getId())).isEqualTo(1);
        assertThat(gateway.confirmCalls()).hasSize(1);
        assertThat(reservedCount()).isEqualTo(1);
    }
}
