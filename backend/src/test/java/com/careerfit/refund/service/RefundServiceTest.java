package com.careerfit.refund.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.application.domain.ApplicationAnswers;
import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.InMemoryApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.repository.InMemoryCohortRepository;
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
                new KeyedLocks(), clock);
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
                new FakePaymentGateway.CancelCall("pay-key", "회원 요청", null)); // 전액 취소는 금액을 보내지 않는다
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
                new FakePaymentGateway.CancelCall("pay-key", "개인 사정", 800_000L));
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

    @Test
    void PG_취소가_실패하면_환불은_FAILED로_남고_결제와_지원서는_그대로다() {
        gateway.failNextCancel(new PaymentGatewayException("NOT_CANCELABLE_PAYMENT", "취소할 수 없는 결제입니다.", false));

        assertThatThrownBy(this::refund)
                .isInstanceOf(BusinessException.class)
                .hasMessage("취소할 수 없는 결제입니다.");
        assertThat(refunds.findByPaymentId(paymentId).getFirst().getStatus()).isEqualTo(RefundStatus.FAILED);
        assertThat(payments.findById(paymentId).orElseThrow().getStatus()).isEqualTo(PaymentStatus.DONE);
        assertThat(applications.findById(applicationId).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.CONFIRMED);
        assertThat(reservedCount()).isEqualTo(1);

        // 다시 요청하면 환불된다
        assertThat(refund().status()).isEqualTo("CANCELED");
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
}
