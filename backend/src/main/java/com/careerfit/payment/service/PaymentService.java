package com.careerfit.payment.service;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.coupon.domain.Coupon;
import com.careerfit.coupon.service.CouponService;
import com.careerfit.course.domain.Course;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.global.lock.KeyedLocks;
import com.careerfit.member.repository.MemberRepository;
import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentPrice;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.payment.dto.PaymentConfirmRequest;
import com.careerfit.payment.dto.PaymentPrepareRequest;
import com.careerfit.payment.dto.PaymentQuoteResponse;
import com.careerfit.payment.dto.PaymentReadyResponse;
import com.careerfit.payment.dto.PaymentResponse;
import com.careerfit.payment.gateway.PaymentGateway;
import com.careerfit.payment.gateway.PaymentGatewayException;
import com.careerfit.payment.gateway.PgApproval;
import com.careerfit.payment.repository.PaymentRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 결제 준비(정원 선점)와 승인 (FR-PAY-01~08, CLAUDE.md 도메인 규칙 3~5).
 *
 * <h2>지원서 단위 잠금</h2>
 * 같은 지원서의 결제 준비·승인·환불은 한 번에 하나씩만 실행한다 (KeyedLocks, db-design.md 8.3).
 * 결제창을 두 개 열거나 승인 요청이 두 번 와도 자리를 두 개 잡거나 두 번 승인하지 않기 위해서다.
 *
 * <h2>자리(reserved_count) 계산</h2>
 * 결제 준비 +1, 승인 그대로, 실패·만료 -1 (db-design.md 8.1).
 * READY인 결제를 다른 상태로 바꿀 때는 항상 updateIfStatus(..., READY)를 쓰고, 실제로 바뀌었을 때만 자리를 반환한다 (8.2).
 * 선점 만료 스케줄러는 지원서 잠금 없이 돌기 때문에, 승인 중인 결제와 동시에 같은 결제를 바꾸려 할 수 있다.
 * 이때 한쪽만 성공하므로 자리를 두 번 반환하거나 만료된 자리로 승인하지 않는다.
 */
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final ApplicationRepository applicationRepository;
    private final CohortRepository cohortRepository;
    private final CourseRepository courseRepository;
    private final MemberRepository memberRepository;
    private final PaymentGateway paymentGateway;
    private final PaymentNotifier notifier;
    private final CouponService couponService;
    private final Clock clock;

    /** 지원서 id별 잠금. 환불(RefundService)과 같은 객체를 함께 쓴다. */
    private final KeyedLocks applicationLocks;

    public PaymentService(PaymentRepository paymentRepository, ApplicationRepository applicationRepository,
                          CohortRepository cohortRepository, CourseRepository courseRepository,
                          MemberRepository memberRepository, PaymentGateway paymentGateway,
                          PaymentNotifier notifier, CouponService couponService, KeyedLocks applicationLocks,
                          Clock clock) {
        this.paymentRepository = paymentRepository;
        this.applicationRepository = applicationRepository;
        this.cohortRepository = cohortRepository;
        this.courseRepository = courseRepository;
        this.memberRepository = memberRepository;
        this.paymentGateway = paymentGateway;
        this.notifier = notifier;
        this.couponService = couponService;
        this.applicationLocks = applicationLocks;
        this.clock = clock;
    }

    /**
     * 결제 금액 미리 보기 (U-08 금액 요약, FR-EXT-02·03). 정가 → 얼리버드 → 쿠폰 순서로 계산한다.
     * 쿠폰 코드를 쓸 수 없으면 400 COUPON_NOT_AVAILABLE과 이유. 자리를 잡거나 쿠폰을 쓰지는 않는다.
     */
    public PaymentQuoteResponse quote(long memberId, long applicationId, String couponCode) {
        CohortApplication application = findOwnApplication(memberId, applicationId);
        Cohort cohort = cohortRepository.findById(application.getCohortId()).orElseThrow();
        Coupon coupon = findCoupon(new PaymentPrepareRequest(couponCode), memberId);
        return PaymentQuoteResponse.of(PaymentPrice.of(cohort, coupon, now()), cohort.getEarlyBirdEndAt(), coupon);
    }

    /** 쿠폰 없이 결제 준비 */
    public PaymentReadyResponse prepare(long memberId, long applicationId) {
        return prepare(memberId, applicationId, PaymentPrepareRequest.NO_COUPON);
    }

    /**
     * 결제 준비 (FR-PAY-01~03). 주문 번호와 금액을 서버가 정해 저장하고 자리를 10분 동안 선점한다.
     * <ul>
     *   <li>남의 지원서면 403 FORBIDDEN, 합격(ACCEPTED)이 아니면 400 INVALID_APPLICATION_STATUS</li>
     *   <li>결제 기한이 지났으면 400 PAYMENT_DEADLINE_PASSED</li>
     *   <li>남은 자리가 없으면 409 COHORT_FULL. 지원서는 ACCEPTED로 남는다</li>
     *   <li>쿠폰을 쓸 수 없으면 400 COUPON_NOT_AVAILABLE</li>
     * </ul>
     * 금액은 이 시각의 가격(얼리버드)과 쿠폰으로 정한다 (FR-EXT-02, 03). 쿠폰 사용 기록은 승인 직전에 남긴다.
     * 이미 선점 중인 결제가 있으면(결제창을 닫고 다시 누른 경우) 자리를 새로 잡지 않고 그 자리를 새 결제로 넘긴다.
     */
    public PaymentReadyResponse prepare(long memberId, long applicationId, PaymentPrepareRequest request) {
        return applicationLocks.withLock(applicationId, () -> {
            CohortApplication application = findOwnApplication(memberId, applicationId);
            if (application.getStatus() != ApplicationStatus.ACCEPTED) {
                throw new BusinessException(ErrorCode.INVALID_APPLICATION_STATUS,
                        "합격 후 결제 대기 중인 지원서만 결제할 수 있습니다.");
            }
            LocalDateTime now = now();
            if (application.isPaymentDeadlinePassed(now)) {
                throw new BusinessException(ErrorCode.PAYMENT_DEADLINE_PASSED);
            }
            Cohort cohort = cohortRepository.findById(application.getCohortId()).orElseThrow();
            if (cohort.getStatus() == CohortStatus.CANCELED) {
                throw new BusinessException(ErrorCode.COHORT_CANCELED);
            }
            Coupon coupon = findCoupon(request, memberId);
            PaymentPrice price = PaymentPrice.of(cohort, coupon, now);
            if (price.regularPrice() <= 0) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "결제할 금액이 없는 기수입니다.");
            }

            boolean seatHandedOver = false;
            Optional<Payment> ready = findReadyPayment(applicationId);
            if (ready.isPresent()) {
                Payment previous = ready.get();
                if (previous.isReservationExpired(now)) {
                    // 시간이 지난 선점은 여기서 정리한다 (서버가 잠들어 스케줄러가 못 돌았을 수 있다).
                    expireIfReady(previous, cohort.getId(), now);
                } else {
                    // 잡아 둔 자리를 새 결제 시도로 넘긴다. 자리 수는 그대로다.
                    seatHandedOver = paymentRepository.updateIfStatus(
                            previous.fail("새 결제 시도로 대체됨", now), PaymentStatus.READY);
                }
            }
            if (!seatHandedOver) {
                reserveSeat(cohort.getId());
            }

            Payment payment = paymentRepository.save(
                    Payment.ready(applicationId, newOrderId(), price.amount(),
                            coupon == null ? null : coupon.getId(), price.couponDiscount(), now));
            return PaymentReadyResponse.of(payment, orderName(cohort));
        });
    }

    /**
     * 결제 승인 (FR-PAY-04~07).
     * <ol>
     *   <li>저장된 결제를 주문 번호로 찾고, 금액이 저장된 금액과 같은지 확인한다 (다르면 400 PAYMENT_AMOUNT_MISMATCH)</li>
     *   <li>선점 10분이 지났으면 자리를 반환하고 400 PAYMENT_RESERVATION_EXPIRED</li>
     *   <li>PG 승인 API를 호출한다. 거절되면 자리를 반환하고 400 PAYMENT_FAILED</li>
     *   <li>결제 DONE, 지원서 CONFIRMED로 저장한다. 저장에 실패하면 PG 결제를 취소한다(보상 처리)</li>
     * </ol>
     * 같은 승인 요청이 다시 오면(새로고침 등) PG를 다시 부르지 않고 처음 결과를 그대로 돌려준다 (멱등).
     */
    public PaymentResponse confirm(long memberId, PaymentConfirmRequest request) {
        Payment found = paymentRepository.findByOrderId(request.orderId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "결제 정보를 찾을 수 없습니다."));

        return applicationLocks.withLock(found.getApplicationId(), () -> {
            // 잠금을 기다리는 동안 다른 요청이 처리했을 수 있으므로 잠근 뒤에 다시 읽는다.
            Payment payment = paymentRepository.findById(found.getId()).orElseThrow();
            CohortApplication application = findOwnApplication(memberId, payment.getApplicationId());
            Cohort cohort = cohortRepository.findById(application.getCohortId()).orElseThrow();

            if (payment.getStatus() == PaymentStatus.DONE && request.paymentKey().equals(payment.getPaymentKey())) {
                return PaymentResponse.of(payment, application, orderName(cohort)); // 이미 승인된 같은 요청
            }
            if (payment.getStatus() != PaymentStatus.READY) {
                throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED);
            }
            if (payment.getAmount() != request.amount()) {
                log.warn("결제 금액 불일치 (orderId {}): 저장 {}원, 요청 {}원",
                        payment.getOrderId(), payment.getAmount(), request.amount());
                throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
            }
            if (payment.isReservationExpired(now())) {
                expireIfReady(payment, cohort.getId(), now());
                throw new BusinessException(ErrorCode.PAYMENT_RESERVATION_EXPIRED);
            }
            if (application.getStatus() != ApplicationStatus.ACCEPTED) {
                throw new BusinessException(ErrorCode.INVALID_APPLICATION_STATUS);
            }
            if (cohort.getStatus() == CohortStatus.CANCELED) {
                // 결제창을 연 사이에 폐강됐다. PG 승인 전이므로 돈은 빠져나가지 않았다. 잡아 둔 자리를 돌려준다.
                // 폐강 배치도 같은 지원서 잠금 안에서 지원서를 처리하므로, 잠금 안에서 확인하면 둘이 엇갈리지 않는다.
                if (paymentRepository.updateIfStatus(payment.fail("폐강", now()), PaymentStatus.READY)) {
                    cohortRepository.releaseSeat(cohort.getId());
                }
                throw new BusinessException(ErrorCode.COHORT_CANCELED);
            }

            if (payment.getCouponId() != null
                    && !couponService.use(payment.getCouponId(), application.getMemberId(), payment.getId())) {
                // 결제창을 연 사이에 쿠폰이 모두 쓰였거나, 같은 쿠폰을 다른 결제에서 먼저 썼다. PG 승인 전이라 돈은 빠져나가지 않았다.
                if (paymentRepository.updateIfStatus(payment.fail("쿠폰 사용 불가", now()), PaymentStatus.READY)) {
                    cohortRepository.releaseSeat(cohort.getId());
                }
                throw new BusinessException(ErrorCode.COUPON_NOT_AVAILABLE,
                        "쿠폰이 모두 소진되었거나 이미 사용되어 결제하지 못했습니다. 다시 결제해 주세요.");
            }

            PgApproval approval = approveAtGateway(payment, request.paymentKey(), cohort.getId());
            return saveApproval(payment, application, cohort, approval);
        });
    }

    /** PG 승인 호출. 실패하면 결제를 FAILED로 바꾸고 자리를 반환한다. */
    private PgApproval approveAtGateway(Payment payment, String paymentKey, long cohortId) {
        try {
            return paymentGateway.confirm(paymentKey, payment.getOrderId(), payment.getAmount());
        } catch (PaymentGatewayException e) {
            log.warn("PG 승인 실패 (orderId {}): [{}] {}", payment.getOrderId(), e.code(), e.getMessage());
            if (e.uncertain()) {
                // 응답을 못 받았으면 PG에서는 승인됐을 수도 있다. 자리를 반환하기 전에 취소를 한 번 요청해 둔다.
                cancelAtGatewayQuietly(paymentKey, "승인 결과를 확인하지 못해 취소");
            }
            if (paymentRepository.updateIfStatus(payment.fail(e.getMessage(), now()), PaymentStatus.READY)) {
                cohortRepository.releaseSeat(cohortId);
            }
            couponService.restore(payment.getId());
            throw new BusinessException(ErrorCode.PAYMENT_FAILED, e.getMessage());
        }
    }

    /**
     * PG 승인 뒤 저장. 여기서 실패하면 돈은 빠져나갔는데 수강 확정이 안 된 상태가 되므로
     * PG 결제를 취소한다(보상 처리, FR-PAY-07).
     * <ul>
     *   <li>결제를 READY → DONE으로 바꾸지 못함: 승인하는 사이에 스케줄러가 선점을 만료시켰다.
     *       자리는 이미 반환됐으므로 PG 결제만 취소하고 400 PAYMENT_RESERVATION_EXPIRED</li>
     *   <li>지원서를 ACCEPTED → CONFIRMED로 바꾸지 못함(기한 만료 등) 또는 저장 중 오류:
     *       PG 결제를 취소하고 결제를 FAILED로 되돌려 자리를 반환한 뒤 400 PAYMENT_FAILED</li>
     * </ul>
     */
    private PaymentResponse saveApproval(Payment ready, CohortApplication accepted, Cohort cohort,
                                         PgApproval approval) {
        LocalDateTime now = now();
        Payment done = ready.approve(approval.paymentKey(), approval.method(),
                approval.approvedAt() != null ? approval.approvedAt() : now, now);
        if (!paymentRepository.updateIfStatus(done, PaymentStatus.READY)) {
            log.warn("승인 중에 선점이 만료됨. PG 결제를 취소한다 (orderId {})", ready.getOrderId());
            cancelAtGatewayQuietly(approval.paymentKey(), "결제 시간 초과");
            couponService.restore(ready.getId());
            throw new BusinessException(ErrorCode.PAYMENT_RESERVATION_EXPIRED);
        }

        CohortApplication confirmed = accepted.confirm(now);
        boolean applicationSaved;
        try {
            applicationSaved = applicationRepository.updateIfStatus(confirmed, ApplicationStatus.ACCEPTED);
        } catch (RuntimeException e) {
            log.error("PG 승인 후 지원서 저장 실패 (orderId {})", ready.getOrderId(), e);
            applicationSaved = false;
        }
        if (!applicationSaved) {
            log.error("PG 승인 후 수강 확정을 저장하지 못함. PG 결제를 취소한다 (orderId {})", ready.getOrderId());
            cancelAtGatewayQuietly(approval.paymentKey(), "결제 처리 중 서버 오류");
            rollBack(done, cohort.getId());
            couponService.restore(done.getId());
            throw new BusinessException(ErrorCode.PAYMENT_FAILED,
                    "결제를 처리하지 못해 결제를 취소했습니다. 잠시 후 다시 시도해 주세요.");
        }

        // 저장이 끝난 뒤에 메일을 보낸다. 메일이 실패해도 결제는 그대로 둔다.
        String orderName = orderName(cohort);
        memberRepository.findById(confirmed.getMemberId())
                .ifPresent(member -> notifier.notifyConfirmed(member, done, orderName));
        log.info("결제 승인 완료 (orderId {}, 지원서 id {})", done.getOrderId(), confirmed.getId());
        return PaymentResponse.of(done, confirmed, orderName);
    }

    /**
     * 승인(DONE)으로 저장한 결제를 취소(CANCELED)로 바꾸고 자리를 반환한다. PG 결제는 호출한 쪽이 이미 취소했다.
     * DB를 붙이면 결제·지원서 저장을 한 트랜잭션으로 묶어, 지원서 저장이 실패하면 결제 저장도 함께 롤백된다.
     */
    private void rollBack(Payment done, long cohortId) {
        try {
            if (paymentRepository.updateIfStatus(done.cancel("승인 후 저장 실패로 결제 취소", now()), PaymentStatus.DONE)) {
                cohortRepository.releaseSeat(cohortId);
            }
        } catch (RuntimeException e) {
            log.error("결제 되돌리기 실패. 수동 확인 필요 (orderId {})", done.getOrderId(), e);
        }
    }

    /**
     * 취소 요청. 실패해도 예외를 던지지 않고, 사람이 확인할 수 있게 로그를 남긴다.
     * 한 번만 요청하고 다시 시도하지 않으므로 멱등 키는 보내지 않는다. (환불은 재시도하므로 멱등 키를 쓴다)
     */
    private void cancelAtGatewayQuietly(String paymentKey, String reason) {
        try {
            paymentGateway.cancel(paymentKey, reason, null, null);
        } catch (PaymentGatewayException e) {
            // 승인되지 않은 결제를 취소하면 PG가 거절한다. 그 경우는 문제없다.
            log.warn("PG 취소 요청 실패 (paymentKey {}): [{}] {}", paymentKey, e.code(), e.getMessage());
        }
    }

    /**
     * 선점 10분이 지난 결제를 모두 EXPIRED로 바꾸고 자리를 반환한다 (FR-PAY-08). 스케줄러가 1분마다 부른다.
     *
     * @return 만료시킨 결제 수
     */
    public int expireReservations() {
        LocalDateTime now = now();
        int expired = 0;
        for (Payment payment : paymentRepository.findExpiredReservations(now)) {
            long cohortId = applicationRepository.findById(payment.getApplicationId()).orElseThrow().getCohortId();
            if (expireIfReady(payment, cohortId, now)) {
                expired++;
            }
        }
        return expired;
    }

    /** 자리 하나 선점. 꽉 찼으면 시간이 지난 선점을 정리한 뒤 한 번 더 시도한다. 그래도 없으면 409 COHORT_FULL */
    private void reserveSeat(long cohortId) {
        if (cohortRepository.reserveSeat(cohortId)) {
            return;
        }
        // 서버가 잠들어 있던 동안 만료된 선점이 자리를 차지하고 있을 수 있다 (Render 무료 요금제).
        if (expireReservations() > 0 && cohortRepository.reserveSeat(cohortId)) {
            return;
        }
        throw new BusinessException(ErrorCode.COHORT_FULL);
    }

    /** 결제가 아직 READY면 EXPIRED로 바꾸고 자리를 반환한다. 다른 요청이 먼저 바꿨으면 아무것도 하지 않는다. */
    private boolean expireIfReady(Payment payment, long cohortId, LocalDateTime now) {
        if (!paymentRepository.updateIfStatus(payment.expire(now), PaymentStatus.READY)) {
            return false;
        }
        cohortRepository.releaseSeat(cohortId);
        log.info("결제 선점 만료 (orderId {})", payment.getOrderId());
        return true;
    }

    /** 요청에 쿠폰 코드가 있으면 지금 쓸 수 있는 쿠폰, 없으면 null */
    private Coupon findCoupon(PaymentPrepareRequest request, long memberId) {
        return request.hasCoupon() ? couponService.findUsable(request.couponCode(), memberId) : null;
    }

    private Optional<Payment> findReadyPayment(long applicationId) {
        return paymentRepository.findByApplicationId(applicationId).stream()
                .filter(payment -> payment.getStatus() == PaymentStatus.READY)
                .findFirst();
    }

    private CohortApplication findOwnApplication(long memberId, long applicationId) {
        CohortApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "지원서를 찾을 수 없습니다."));
        if (!application.isOwnedBy(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "본인의 지원서만 결제할 수 있습니다.");
        }
        return application;
    }

    /** 결제창에 보일 상품 이름 (예: "백엔드 자바 스프링 부트캠프 12기") */
    private String orderName(Cohort cohort) {
        Course course = courseRepository.findById(cohort.getCourseId()).orElseThrow();
        return course.getTitle() + " " + cohort.getGeneration() + "기";
    }

    /** 주문 번호: 추측할 수 없는 무작위 값 (토스 규칙: 영문·숫자·-·_ 6~64자) */
    private static String newOrderId() {
        return "CF-" + UUID.randomUUID();
    }

    /** 지금 시각 (초 단위, ApplicationService와 같은 이유) */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
