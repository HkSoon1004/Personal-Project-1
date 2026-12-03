package com.careerfit.refund.service;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.global.lock.KeyedLocks;
import com.careerfit.member.repository.MemberRepository;
import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.payment.gateway.PaymentGateway;
import com.careerfit.payment.gateway.PaymentGatewayException;
import com.careerfit.payment.repository.PaymentRepository;
import com.careerfit.payment.service.PaymentNotifier;
import com.careerfit.refund.domain.Refund;
import com.careerfit.refund.domain.RefundPolicy;
import com.careerfit.refund.domain.RefundQuote;
import com.careerfit.refund.dto.MyPaymentResponse;
import com.careerfit.refund.dto.RefundRequest;
import com.careerfit.refund.repository.RefundRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 환불과 결제·환불 내역 (FR-RFD-01~04, FR-APP-04).
 *
 * 환불 순서: 환불액 계산(RefundPolicy) → 환불 기록 저장(REQUESTED) → PG 취소 → 환불 DONE, 결제 CANCELED(전액) 또는
 * PARTIAL_CANCELED(일부), 지원서 REFUNDED, 자리 반환 → 안내 메일.
 * 같은 결제에 환불을 두 번 눌러도 PG 취소가 한 번만 되도록 결제·승인과 같은 지원서 단위 잠금(KeyedLocks) 안에서 한다.
 */
public class RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);

    /** 내역에 보여 줄 결제: 승인된 적이 있는 결제만 (준비·실패·만료된 시도는 빼고) */
    private static final Set<PaymentStatus> PAID = Set.of(
            PaymentStatus.DONE, PaymentStatus.PARTIAL_CANCELED, PaymentStatus.CANCELED);

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final ApplicationRepository applicationRepository;
    private final CohortRepository cohortRepository;
    private final CourseRepository courseRepository;
    private final MemberRepository memberRepository;
    private final PaymentGateway paymentGateway;
    private final PaymentNotifier notifier;
    private final RefundPolicy refundPolicy;
    private final KeyedLocks applicationLocks;
    private final Clock clock;

    public RefundService(PaymentRepository paymentRepository, RefundRepository refundRepository,
                         ApplicationRepository applicationRepository, CohortRepository cohortRepository,
                         CourseRepository courseRepository, MemberRepository memberRepository,
                         PaymentGateway paymentGateway, PaymentNotifier notifier, RefundPolicy refundPolicy,
                         KeyedLocks applicationLocks, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.applicationRepository = applicationRepository;
        this.cohortRepository = cohortRepository;
        this.courseRepository = courseRepository;
        this.memberRepository = memberRepository;
        this.paymentGateway = paymentGateway;
        this.notifier = notifier;
        this.refundPolicy = refundPolicy;
        this.applicationLocks = applicationLocks;
        this.clock = clock;
    }

    /** 내 결제·환불 내역. 최근에 결제한 순. 결제 완료(DONE)인 건은 지금 환불하면 얼마인지 함께 준다. */
    public List<MyPaymentResponse> getMyPayments(long memberId) {
        // 지금은 메모리 저장소라 지원서마다 결제를 찾아도 빠르다. DB를 붙이면 JOIN 한 번으로 바꾼다.
        return applicationRepository.findByMemberId(memberId).stream()
                .flatMap(application -> paymentRepository.findByApplicationId(application.getId()).stream()
                        .filter(payment -> PAID.contains(payment.getStatus()))
                        .map(payment -> toResponse(payment, application)))
                .sorted(Comparator.comparing(MyPaymentResponse::approvedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    /**
     * 환불 요청 (FR-RFD-01~04).
     * <ul>
     *   <li>남의 결제면 403 FORBIDDEN, 없으면 404 NOT_FOUND</li>
     *   <li>결제 완료(DONE)가 아니면(이미 환불됨 등) 409 PAYMENT_ALREADY_PROCESSED</li>
     *   <li>환불 규정상 돌려줄 금액이 없으면(교육 기간 1/2 경과 후) 400 REFUND_NOT_ALLOWED</li>
     *   <li>PG 취소가 실패하면 환불을 FAILED로 기록하고 400 REFUND_FAILED. 결제·지원서는 그대로다</li>
     * </ul>
     */
    public MyPaymentResponse refund(long memberId, long paymentId, RefundRequest request) {
        Payment found = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "결제 정보를 찾을 수 없습니다."));

        return applicationLocks.withLock(found.getApplicationId(), () -> {
            Payment payment = paymentRepository.findById(paymentId).orElseThrow();
            CohortApplication application = applicationRepository.findById(payment.getApplicationId()).orElseThrow();
            if (!application.isOwnedBy(memberId)) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "본인의 결제만 환불할 수 있습니다.");
            }
            if (payment.getStatus() != PaymentStatus.DONE || application.getStatus() != ApplicationStatus.CONFIRMED) {
                throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED, "환불할 수 있는 결제가 아닙니다.");
            }

            Cohort cohort = cohortRepository.findById(application.getCohortId()).orElseThrow();
            RefundQuote quote = quote(payment, cohort);
            if (!quote.isRefundable()) {
                throw new BusinessException(ErrorCode.REFUND_NOT_ALLOWED,
                        "교육 기간의 1/2이 지나 환불할 수 없습니다.");
            }

            Refund refund = refundRepository.save(Refund.request(payment.getId(), quote.amount(), request.reason(), now()));
            boolean fullRefund = quote.amount() == payment.getAmount();
            try {
                paymentGateway.cancel(payment.getPaymentKey(), request.reason(), fullRefund ? null : quote.amount());
            } catch (PaymentGatewayException e) {
                // 결제·지원서는 그대로 두므로 다시 요청할 수 있다. 자동 재시도는 2차(FR-RFD-05)에서 한다.
                log.warn("PG 환불 실패 (orderId {}): [{}] {}", payment.getOrderId(), e.code(), e.getMessage());
                refundRepository.update(refund.fail(now()));
                throw new BusinessException(ErrorCode.REFUND_FAILED, e.getMessage());
            }

            return completeRefund(payment, application, cohort, refund, fullRefund, request.reason());
        });
    }

    /**
     * PG 취소가 끝난 뒤 저장. 돈은 이미 돌려줬으므로 여기서 실패해도 되돌리지 않고 로그를 남긴다.
     * (DB를 붙이면 이 저장들을 한 트랜잭션으로 묶는다)
     */
    private MyPaymentResponse completeRefund(Payment payment, CohortApplication application, Cohort cohort,
                                             Refund refund, boolean fullRefund, String reason) {
        LocalDateTime now = now();
        Refund done = refundRepository.update(refund.complete(now));
        Payment canceled = fullRefund ? payment.cancel(reason, now) : payment.partialCancel(reason, now);
        if (!paymentRepository.updateIfStatus(canceled, PaymentStatus.DONE)) {
            log.error("환불 후 결제 상태 저장 실패. 수동 확인 필요 (orderId {})", payment.getOrderId());
        }
        if (applicationRepository.updateIfStatus(application.refund(now), ApplicationStatus.CONFIRMED)) {
            cohortRepository.releaseSeat(cohort.getId());
        } else {
            log.error("환불 후 지원서 상태 저장 실패. 수동 확인 필요 (지원서 id {})", application.getId());
        }

        String orderName = orderName(cohort);
        memberRepository.findById(application.getMemberId())
                .ifPresent(member -> notifier.notifyRefunded(member, orderName, done.getAmount()));
        log.info("환불 완료 (orderId {}, {}원)", payment.getOrderId(), done.getAmount());
        return MyPaymentResponse.of(canceled, orderName, null, done);
    }

    private MyPaymentResponse toResponse(Payment payment, CohortApplication application) {
        Cohort cohort = cohortRepository.findById(application.getCohortId()).orElseThrow();
        RefundQuote quote = payment.getStatus() == PaymentStatus.DONE ? quote(payment, cohort) : null;
        Refund latest = refundRepository.findByPaymentId(payment.getId()).stream().findFirst().orElse(null);
        return MyPaymentResponse.of(payment, orderName(cohort), quote, latest);
    }

    private RefundQuote quote(Payment payment, Cohort cohort) {
        return refundPolicy.calculate(payment.getAmount(), cohort.getStartDate(), cohort.getEndDate(),
                cohort.getStatus() == CohortStatus.CANCELED, LocalDate.now(clock));
    }

    private String orderName(Cohort cohort) {
        return courseRepository.findById(cohort.getCourseId()).orElseThrow().getTitle()
                + " " + cohort.getGeneration() + "기";
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
