package com.careerfit.refund.service;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.coupon.service.CouponService;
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
import com.careerfit.refund.domain.RefundStatus;
import com.careerfit.refund.dto.MyPaymentResponse;
import com.careerfit.refund.dto.RefundRequest;
import com.careerfit.refund.repository.RefundRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 환불과 결제·환불 내역 (FR-RFD-01~04, FR-APP-04).
 *
 * 환불 순서: 환불액 계산(RefundPolicy) → 환불 기록 저장(REQUESTED) → PG 취소 → 환불 DONE, 결제 CANCELED(전액) 또는
 * PARTIAL_CANCELED(일부), 지원서 REFUNDED, 자리 반환, 전액 환불이면 쿠폰 복원 → 안내 메일.
 * PG 취소가 실패하면 환불을 FAILED로 두고 5분 간격으로 최대 3번 자동으로 다시 시도한다 (FR-RFD-05, Refund 참고).
 * 같은 결제에 환불을 두 번 눌러도 PG 취소가 한 번만 되도록 결제·승인과 같은 지원서 단위 잠금(KeyedLocks) 안에서 한다.
 */
public class RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundService.class);

    /** 폐강 환불의 사유. 마이페이지와 관리자 화면에 그대로 보인다 */
    static final String COHORT_CANCELED_REASON = "폐강";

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
    private final CouponService couponService;
    private final KeyedLocks applicationLocks;
    private final Clock clock;

    public RefundService(PaymentRepository paymentRepository, RefundRepository refundRepository,
                         ApplicationRepository applicationRepository, CohortRepository cohortRepository,
                         CourseRepository courseRepository, MemberRepository memberRepository,
                         PaymentGateway paymentGateway, PaymentNotifier notifier, RefundPolicy refundPolicy,
                         CouponService couponService, KeyedLocks applicationLocks, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.applicationRepository = applicationRepository;
        this.cohortRepository = cohortRepository;
        this.courseRepository = courseRepository;
        this.memberRepository = memberRepository;
        this.paymentGateway = paymentGateway;
        this.notifier = notifier;
        this.refundPolicy = refundPolicy;
        this.couponService = couponService;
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
     *   <li>이미 처리 중인 환불(다시 시도를 기다리는 중 포함)이 있으면 409 REFUND_IN_PROGRESS</li>
     *   <li>결제 완료(DONE)가 아니면(이미 환불됨 등) 409 PAYMENT_ALREADY_PROCESSED</li>
     *   <li>환불 규정상 돌려줄 금액이 없으면(교육 기간 1/2 경과 후) 400 REFUND_NOT_ALLOWED</li>
     *   <li>PG 취소가 실패해도 오류로 돌려주지 않는다. 환불을 FAILED로 기록하고 자동으로 다시 시도하며(FR-RFD-05),
     *       응답의 refund.status가 FAILED라서 화면은 "환불 처리 중"으로 보여 준다. 결제·지원서는 환불이 끝날 때 바뀐다</li>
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
            if (latestRefund(payment).filter(Refund::isInProgress).isPresent()) {
                throw new BusinessException(ErrorCode.REFUND_IN_PROGRESS);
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
            executeRefund(refund, payment, application, cohort);
            return toResponse(paymentRepository.findById(paymentId).orElseThrow(), application);
        });
    }

    /**
     * 폐강된 기수의 수강 확정자 환불 (FR-EXT-04). 폐강 배치가 지원서마다 부른다.
     * 환불 규정의 "폐강" 칸이라 결제액 전액을 돌려준다. PG 취소가 실패하면 회원 환불과 똑같이 자동으로 다시 시도한다.
     *
     * @return 환불을 시작했으면 true. 수강 확정이 아니거나 이미 처리 중인 환불이 있으면 false
     */
    public boolean refundForCanceledCohort(long applicationId) {
        return applicationLocks.withLock(applicationId, () -> {
            CohortApplication application = applicationRepository.findById(applicationId).orElseThrow();
            if (application.getStatus() != ApplicationStatus.CONFIRMED) {
                return false;
            }
            Payment payment = paymentRepository.findByApplicationId(applicationId).stream()
                    .filter(p -> p.getStatus() == PaymentStatus.DONE)
                    .findFirst().orElse(null);
            if (payment == null) {
                log.error("수강 확정인데 결제 완료 기록이 없음. 수동 확인 필요 (지원서 id {})", applicationId);
                return false;
            }
            if (latestRefund(payment).filter(Refund::isInProgress).isPresent()) {
                return false;
            }
            Cohort cohort = cohortRepository.findById(application.getCohortId()).orElseThrow();
            RefundQuote quote = quote(payment, cohort);
            Refund refund = refundRepository.save(
                    Refund.request(payment.getId(), quote.amount(), COHORT_CANCELED_REASON, now()));
            executeRefund(refund, payment, application, cohort);
            return true;
        });
    }

    /**
     * 실패한 환불 자동 재시도 (FR-RFD-05). 스케줄러가 1분마다 부르고, 실패 후 5분이 지난 환불만 다시 시도한다.
     *
     * @return 다시 시도한 환불 수 (성공·실패 모두)
     */
    public int retryFailedRefunds() {
        LocalDateTime now = now();
        int retried = 0;
        for (Refund refund : refundRepository.findByStatus(RefundStatus.FAILED)) {
            if (refund.isAutoRetryDue(now) && retry(refund.getId(), false)) {
                retried++;
            }
        }
        return retried;
    }

    /**
     * 관리자가 실패한 환불을 직접 다시 시도한다 (A-05 "다시 시도" 버튼). 자동 재시도 횟수와 관계없이 할 수 있다.
     * 없으면 404 NOT_FOUND, 실패한 환불이 아니면 409 PAYMENT_ALREADY_PROCESSED.
     *
     * @return 환불한 결제의 id (화면에 바뀐 결제 한 건을 돌려주기 위해)
     */
    public long retryByAdmin(long refundId) {
        Refund refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "환불 기록을 찾을 수 없습니다."));
        if (!retry(refund.getId(), true)) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED, "다시 시도할 수 있는 환불이 아닙니다.");
        }
        return refund.getPaymentId();
    }

    /** 실패한 환불 하나를 지원서 잠금 안에서 다시 시도한다. 잠금을 기다리는 사이 상태가 바뀌었으면 하지 않는다. */
    private boolean retry(long refundId, boolean byAdmin) {
        Refund found = refundRepository.findById(refundId).orElseThrow();
        Payment paymentForLock = paymentRepository.findById(found.getPaymentId()).orElseThrow();
        return applicationLocks.withLock(paymentForLock.getApplicationId(), () -> {
            Refund refund = refundRepository.findById(refundId).orElseThrow();
            if (refund.getStatus() != RefundStatus.FAILED || (!byAdmin && !refund.isAutoRetryDue(now()))) {
                return false;
            }
            Payment payment = paymentRepository.findById(refund.getPaymentId()).orElseThrow();
            CohortApplication application = applicationRepository.findById(payment.getApplicationId()).orElseThrow();
            if (payment.getStatus() != PaymentStatus.DONE || application.getStatus() != ApplicationStatus.CONFIRMED) {
                log.error("다시 시도할 환불의 결제·지원서 상태가 맞지 않음. 수동 확인 필요 (환불 id {}, 결제 {}, 지원서 {})",
                        refundId, payment.getStatus(), application.getStatus());
                return false;
            }
            Cohort cohort = cohortRepository.findById(application.getCohortId()).orElseThrow();
            Refund retrying = refundRepository.update(refund.retry(now()));
            log.info("환불 다시 시도 {}회째{} (orderId {})", retrying.getRetryCount(), byAdmin ? ", 관리자" : "",
                    payment.getOrderId());
            executeRefund(retrying, payment, application, cohort);
            return true;
        });
    }

    /**
     * PG 취소를 부르고 결과를 저장한다. 회원 환불, 폐강 환불, 재시도가 모두 이 메서드를 쓴다. 지원서 잠금 안에서 부른다.
     * 멱등 키는 환불 하나마다 고정이라, 응답을 못 받은 취소를 다시 보내도 PG가 두 번 환불하지 않는다.
     *
     * @return 완료(DONE)되었거나 실패(FAILED)한 환불
     */
    private Refund executeRefund(Refund refund, Payment payment, CohortApplication application, Cohort cohort) {
        boolean fullRefund = refund.getAmount() == payment.getAmount();
        try {
            paymentGateway.cancel(payment.getPaymentKey(), refund.getReason(), fullRefund ? null : refund.getAmount(),
                    idempotencyKey(payment, refund));
        } catch (PaymentGatewayException e) {
            Refund failed = refundRepository.update(refund.fail(now()));
            if (failed.needsManualAction()) {
                log.error("PG 환불 실패. 자동 재시도를 모두 실패해 관리자 확인 필요 (orderId {}, 재시도 {}회): [{}] {}",
                        payment.getOrderId(), failed.getRetryCount(), e.code(), e.getMessage());
            } else {
                log.warn("PG 환불 실패. {}분 뒤 다시 시도 (orderId {}, 재시도 {}회): [{}] {}",
                        Refund.RETRY_INTERVAL.toMinutes(), payment.getOrderId(), failed.getRetryCount(),
                        e.code(), e.getMessage());
            }
            return failed;
        }
        return completeRefund(payment, application, cohort, refund, fullRefund);
    }

    /** 토스 Idempotency-Key. 주문 번호(UUID)를 넣어 서버가 재시작해 환불 id가 다시 1부터 시작해도 겹치지 않게 한다. */
    private static String idempotencyKey(Payment payment, Refund refund) {
        return "refund-" + payment.getOrderId() + "-" + refund.getId();
    }

    /**
     * PG 취소가 끝난 뒤 저장. 돈은 이미 돌려줬으므로 여기서 실패해도 되돌리지 않고 로그를 남긴다.
     * (DB를 붙이면 이 저장들을 한 트랜잭션으로 묶는다)
     */
    private Refund completeRefund(Payment payment, CohortApplication application, Cohort cohort, Refund refund,
                                  boolean fullRefund) {
        LocalDateTime now = now();
        Refund done = refundRepository.update(refund.complete(now));
        Payment canceled = fullRefund ? payment.cancel(refund.getReason(), now)
                : payment.partialCancel(refund.getReason(), now);
        if (!paymentRepository.updateIfStatus(canceled, PaymentStatus.DONE)) {
            log.error("환불 후 결제 상태 저장 실패. 수동 확인 필요 (orderId {})", payment.getOrderId());
        }
        if (fullRefund) {
            // 전액 환불(개강 전·폐강)이면 쿠폰을 다시 쓸 수 있게 복원한다. 부분 환불은 사용한 것으로 둔다 (2026-12-07 결정).
            couponService.restore(payment.getId());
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
        return done;
    }

    private Optional<Refund> latestRefund(Payment payment) {
        return refundRepository.findByPaymentId(payment.getId()).stream().findFirst();
    }

    private MyPaymentResponse toResponse(Payment payment, CohortApplication application) {
        Cohort cohort = cohortRepository.findById(application.getCohortId()).orElseThrow();
        RefundQuote quote = payment.getStatus() == PaymentStatus.DONE ? quote(payment, cohort) : null;
        Refund latest = latestRefund(payment).orElse(null);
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
