package com.careerfit.payment.service;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.domain.Course;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.member.repository.MemberRepository;
import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.payment.dto.PaymentConfirmRequest;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 결제 준비(정원 선점)와 승인 (FR-PAY-01~08, CLAUDE.md 도메인 규칙 3~5).
 *
 * <h2>지원서 단위 잠금</h2>
 * 같은 지원서의 결제 준비·승인은 한 번에 하나씩만 실행한다 (db-design.md 8.3).
 * 결제창을 두 개 열거나 승인 요청이 두 번 와도 자리를 두 개 잡거나 두 번 승인하지 않기 위해서다.
 * DB를 붙이면 트랜잭션 안의 "SELECT ... FROM application WHERE id = ? FOR UPDATE"가 이 역할을 맡는다.
 * (synchronized 대신 ReentrantLock을 쓰는 이유: 잠근 채로 PG를 호출하는데, Java 21의 가상 스레드는
 * synchronized 안에서 기다리면 실제 스레드까지 붙잡아 두기 때문이다)
 *
 * <h2>자리(reserved_count) 계산</h2>
 * 결제 준비 +1, 승인 그대로, 실패·만료 -1 (db-design.md 8.1). 자리 반환은 결제 상태를 READY에서
 * 다른 상태로 실제로 바꿨을 때만 한다 (8.2).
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
    private final Clock clock;

    /** 지원서 id → 잠금. 메모리 저장소용이다. */
    private final ConcurrentHashMap<Long, ReentrantLock> applicationLocks = new ConcurrentHashMap<>();

    public PaymentService(PaymentRepository paymentRepository, ApplicationRepository applicationRepository,
                          CohortRepository cohortRepository, CourseRepository courseRepository,
                          MemberRepository memberRepository, PaymentGateway paymentGateway,
                          PaymentNotifier notifier, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.applicationRepository = applicationRepository;
        this.cohortRepository = cohortRepository;
        this.courseRepository = courseRepository;
        this.memberRepository = memberRepository;
        this.paymentGateway = paymentGateway;
        this.notifier = notifier;
        this.clock = clock;
    }

    /**
     * 결제 준비 (FR-PAY-01~03). 주문 번호와 금액을 서버가 정해 저장하고 자리를 10분 동안 선점한다.
     * <ul>
     *   <li>남의 지원서면 403 FORBIDDEN, 합격(ACCEPTED)이 아니면 400 INVALID_APPLICATION_STATUS</li>
     *   <li>결제 기한이 지났으면 400 PAYMENT_DEADLINE_PASSED</li>
     *   <li>남은 자리가 없으면 409 COHORT_FULL. 지원서는 ACCEPTED로 남는다</li>
     * </ul>
     * 이미 선점 중인 결제가 있으면(결제창을 닫고 다시 누른 경우) 자리를 새로 잡지 않고 그 자리를 새 결제로 넘긴다.
     */
    public PaymentReadyResponse prepare(long memberId, long applicationId) {
        return withApplicationLock(applicationId, () -> {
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
            if (cohort.getPrice() <= 0) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "결제할 금액이 없는 기수입니다.");
            }

            Optional<Payment> ready = findReadyPayment(applicationId);
            if (ready.isPresent() && !ready.get().isReservationExpired(now)) {
                // 잡아 둔 자리를 새 결제 시도로 넘긴다. 자리 수는 그대로다.
                paymentRepository.update(ready.get().fail("새 결제 시도로 대체됨", now));
            } else {
                // 시간이 지난 선점은 여기서 정리한다 (서버가 잠들어 스케줄러가 못 돌았을 수 있다).
                ready.ifPresent(expired -> expireReservation(expired, cohort.getId(), now));
                if (!cohortRepository.reserveSeat(cohort.getId())) {
                    throw new BusinessException(ErrorCode.COHORT_FULL);
                }
            }

            Payment payment = paymentRepository.save(
                    Payment.ready(applicationId, newOrderId(), cohort.getPrice(), now));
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

        return withApplicationLock(found.getApplicationId(), () -> {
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
                expireReservation(payment, cohort.getId(), now());
                throw new BusinessException(ErrorCode.PAYMENT_RESERVATION_EXPIRED);
            }
            if (application.getStatus() != ApplicationStatus.ACCEPTED) {
                throw new BusinessException(ErrorCode.INVALID_APPLICATION_STATUS);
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
            paymentRepository.update(payment.fail(e.getMessage(), now()));
            cohortRepository.releaseSeat(cohortId);
            throw new BusinessException(ErrorCode.PAYMENT_FAILED, e.getMessage());
        }
    }

    /**
     * PG 승인 뒤 저장. 여기서 실패하면 돈은 빠져나갔는데 수강 확정이 안 된 상태가 되므로
     * PG 결제를 취소하고(보상 처리, FR-PAY-07) 바꾼 것을 되돌린다.
     */
    private PaymentResponse saveApproval(Payment ready, CohortApplication accepted, Cohort cohort,
                                         PgApproval approval) {
        Payment done;
        CohortApplication confirmed;
        try {
            LocalDateTime now = now();
            done = paymentRepository.update(ready.approve(approval.paymentKey(), approval.method(),
                    approval.approvedAt() != null ? approval.approvedAt() : now, now));
            confirmed = applicationRepository.update(accepted.confirm(now));
        } catch (RuntimeException e) {
            log.error("PG 승인 후 저장 실패. PG 결제를 취소한다 (orderId {})", ready.getOrderId(), e);
            cancelAtGatewayQuietly(approval.paymentKey(), "결제 처리 중 서버 오류");
            rollBack(ready, accepted, cohort.getId());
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
     * 저장 도중 실패했을 때 되돌리기. 메모리 저장소에는 트랜잭션이 없어서 직접 원래 값으로 덮어쓴다.
     * DB를 붙이면 트랜잭션 롤백이 이 일을 하고, 여기서는 결제를 FAILED로 바꾸고 자리를 반환하는 일만 남는다.
     */
    private void rollBack(Payment ready, CohortApplication accepted, long cohortId) {
        try {
            applicationRepository.update(accepted);
            paymentRepository.update(ready.fail("승인 후 저장 실패로 결제 취소", now()));
            cohortRepository.releaseSeat(cohortId);
        } catch (RuntimeException e) {
            log.error("결제 되돌리기 실패. 수동 확인 필요 (orderId {})", ready.getOrderId(), e);
        }
    }

    /** 취소 요청. 실패해도 예외를 던지지 않고, 사람이 확인할 수 있게 로그를 남긴다. */
    private void cancelAtGatewayQuietly(String paymentKey, String reason) {
        try {
            paymentGateway.cancel(paymentKey, reason, null);
        } catch (PaymentGatewayException e) {
            // 승인되지 않은 결제를 취소하면 PG가 거절한다. 그 경우는 문제없다.
            log.warn("PG 취소 요청 실패 (paymentKey {}): [{}] {}", paymentKey, e.code(), e.getMessage());
        }
    }

    /** 선점 만료: 결제를 EXPIRED로 바꾸고 자리를 반환한다 (FR-PAY-08). */
    private void expireReservation(Payment payment, long cohortId, LocalDateTime now) {
        paymentRepository.update(payment.expire(now));
        cohortRepository.releaseSeat(cohortId);
        log.info("결제 선점 만료 (orderId {})", payment.getOrderId());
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

    private <T> T withApplicationLock(long applicationId, Supplier<T> work) {
        ReentrantLock lock = applicationLocks.computeIfAbsent(applicationId, id -> new ReentrantLock());
        lock.lock();
        try {
            return work.get();
        } finally {
            lock.unlock();
        }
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
