package com.careerfit.payment.domain;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 결제 (payment 테이블). 지원서 하나에 결제 시도가 여러 번 있을 수 있고, 시도마다 새 결제와 새 주문 번호를 만든다.
 *
 * 지원서처럼 상태는 의도가 드러나는 메서드(approve, fail, expire)로만 바뀌고, 바뀐 새 결제를 돌려준다.
 * 허용되지 않은 전이는 서버 코드의 실수이므로 IllegalStateException을 던진다.
 * (사용자에게 보여 줄 오류는 PaymentService가 상태를 먼저 확인해서 BusinessException으로 던진다)
 */
public class Payment {

    /** 정원 선점 유지 시간 (FR-PAY-08, 2026-12-03 확정) */
    public static final Duration RESERVATION_PERIOD = Duration.ofMinutes(10);

    private final Long id;
    private final long applicationId;
    /** 서버가 만든 주문 번호. PG에 넘기고, 승인 요청에서 결제를 찾는 열쇠가 된다 */
    private final String orderId;
    /** PG가 결제창에서 돌려주는 결제 키. 승인 전에는 null */
    private final String paymentKey;
    /** 결제 준비 때 서버가 정한 금액 (원). 승인 요청 금액과 비교한다 */
    private final long amount;
    /** 결제 수단 (예: "카드", "간편결제"). 승인 후에 채워진다 */
    private final String method;
    private final PaymentStatus status;
    /** 자리 선점 만료 시각 (준비 시각 + 10분) */
    private final LocalDateTime reservedUntil;
    private final LocalDateTime approvedAt;
    /** 실패·취소 사유 */
    private final String failReason;
    /** 이 결제에 쓴 쿠폰 id. 쿠폰을 안 썼으면 null (FR-EXT-03) */
    private final Long couponId;
    /** 쿠폰 할인 금액 (원). amount는 이 할인을 뺀 금액이다 */
    private final long couponDiscount;
    /** 결제 준비 시각 */
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    private Payment(Long id, long applicationId, String orderId, String paymentKey, long amount, String method,
                    PaymentStatus status, LocalDateTime reservedUntil, LocalDateTime approvedAt, String failReason,
                    LocalDateTime createdAt, LocalDateTime updatedAt,
                    Long couponId, long couponDiscount) {
        this.id = id;
        this.applicationId = applicationId;
        this.orderId = orderId;
        this.paymentKey = paymentKey;
        this.amount = amount;
        this.method = method;
        this.status = status;
        this.reservedUntil = reservedUntil;
        this.approvedAt = approvedAt;
        this.failReason = failReason;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.couponId = couponId;
        this.couponDiscount = couponDiscount;
    }

    /** 결제 준비 (FR-PAY-02). 자리는 이미 선점한 뒤에 만든다. 선점은 지금부터 10분 동안 유지된다. */
    public static Payment ready(long applicationId, String orderId, long amount, LocalDateTime now) {
        return ready(applicationId, orderId, amount, null, 0, now);
    }

    /** 결제 준비. 쿠폰을 쓰면 amount는 쿠폰 할인을 뺀 최종 금액이다. 쿠폰 사용 기록은 승인 직전에 남긴다. */
    public static Payment ready(long applicationId, String orderId, long amount, Long couponId, long couponDiscount,
                                LocalDateTime now) {
        if (amount <= 0) {
            throw new IllegalArgumentException("결제 금액은 0원보다 커야 합니다.");
        }
        return new Payment(null, applicationId, orderId, null, amount, null, PaymentStatus.READY,
                now.plus(RESERVATION_PERIOD), null, null, now, now, couponId, couponDiscount);
    }

    /** 승인 완료 (FR-PAY-05) */
    public Payment approve(String paymentKey, String method, LocalDateTime approvedAt, LocalDateTime now) {
        checkCanChangeTo(PaymentStatus.DONE);
        return new Payment(id, applicationId, orderId, paymentKey, amount, method, PaymentStatus.DONE,
                reservedUntil, approvedAt, null, createdAt, now, couponId, couponDiscount);
    }

    /** 실패. 자리를 갖고 있던 결제(READY)이므로 호출한 쪽이 자리를 반환한다. */
    public Payment fail(String reason, LocalDateTime now) {
        checkCanChangeTo(PaymentStatus.FAILED);
        return new Payment(id, applicationId, orderId, paymentKey, amount, method, PaymentStatus.FAILED,
                reservedUntil, approvedAt, reason, createdAt, now, couponId, couponDiscount);
    }

    /**
     * 승인된 결제의 전액 취소. 환불(M4 5단계)과, 승인 후 저장에 실패했을 때의 보상 처리에서 쓴다.
     * 사유는 failReason에 남긴다. 호출한 쪽이 자리를 반환한다.
     */
    public Payment cancel(String reason, LocalDateTime now) {
        checkCanChangeTo(PaymentStatus.CANCELED);
        return new Payment(id, applicationId, orderId, paymentKey, amount, method, PaymentStatus.CANCELED,
                reservedUntil, approvedAt, reason, createdAt, now, couponId, couponDiscount);
    }

    /** 승인된 결제의 부분 취소 (환불 정책에 따라 결제액의 일부만 돌려줄 때). 호출한 쪽이 자리를 반환한다. */
    public Payment partialCancel(String reason, LocalDateTime now) {
        checkCanChangeTo(PaymentStatus.PARTIAL_CANCELED);
        return new Payment(id, applicationId, orderId, paymentKey, amount, method, PaymentStatus.PARTIAL_CANCELED,
                reservedUntil, approvedAt, reason, createdAt, now, couponId, couponDiscount);
    }

    /** 선점 만료 (FR-PAY-08). 호출한 쪽이 자리를 반환한다. */
    public Payment expire(LocalDateTime now) {
        checkCanChangeTo(PaymentStatus.EXPIRED);
        return new Payment(id, applicationId, orderId, paymentKey, amount, method, PaymentStatus.EXPIRED,
                reservedUntil, approvedAt, failReason, createdAt, now, couponId, couponDiscount);
    }

    /** 선점 시간이 끝났는지. 만료 시각 정각부터 끝난 것으로 본다. */
    public boolean isReservationExpired(LocalDateTime now) {
        return !now.isBefore(reservedUntil);
    }

    private void checkCanChangeTo(PaymentStatus target) {
        if (!status.canChangeTo(target)) {
            throw new IllegalStateException("결제 상태를 " + status + "에서 " + target + "(으)로 바꿀 수 없습니다.");
        }
    }

    /** 저장소가 id를 붙여 돌려줄 때 쓴다. */
    public Payment withId(long id) {
        return new Payment(id, applicationId, orderId, paymentKey, amount, method, status, reservedUntil,
                approvedAt, failReason, createdAt, updatedAt, couponId, couponDiscount);
    }

    public Long getId() {
        return id;
    }

    public long getApplicationId() {
        return applicationId;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getPaymentKey() {
        return paymentKey;
    }

    public long getAmount() {
        return amount;
    }

    public String getMethod() {
        return method;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public LocalDateTime getReservedUntil() {
        return reservedUntil;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public String getFailReason() {
        return failReason;
    }

    public Long getCouponId() {
        return couponId;
    }

    public long getCouponDiscount() {
        return couponDiscount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
