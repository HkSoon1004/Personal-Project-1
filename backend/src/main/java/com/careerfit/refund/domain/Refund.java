package com.careerfit.refund.domain;

import java.time.LocalDateTime;

/**
 * 환불 (refund 테이블). 결제 한 건에 대한 환불 요청 한 번이 환불 한 건이다.
 * 상태는 complete, fail 메서드로만 바뀐다 (REQUESTED → DONE | FAILED).
 */
public class Refund {

    private final Long id;
    private final long paymentId;
    /** RefundPolicy가 계산한 환불액 (원) */
    private final long amount;
    private final String reason;
    private final RefundStatus status;
    /** 재시도 횟수 (2차 FR-RFD-05에서 쓴다) */
    private final int retryCount;
    private final LocalDateTime refundedAt;
    /** 환불 요청 시각 */
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    private Refund(Long id, long paymentId, long amount, String reason, RefundStatus status, int retryCount,
                   LocalDateTime refundedAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.paymentId = paymentId;
        this.amount = amount;
        this.reason = reason;
        this.status = status;
        this.retryCount = retryCount;
        this.refundedAt = refundedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Refund request(long paymentId, long amount, String reason, LocalDateTime now) {
        if (amount <= 0) {
            throw new IllegalArgumentException("환불액은 0원보다 커야 합니다.");
        }
        return new Refund(null, paymentId, amount, reason, RefundStatus.REQUESTED, 0, null, now, now);
    }

    /** PG 취소 성공 */
    public Refund complete(LocalDateTime now) {
        checkRequested();
        return new Refund(id, paymentId, amount, reason, RefundStatus.DONE, retryCount, now, createdAt, now);
    }

    /** PG 취소 실패 */
    public Refund fail(LocalDateTime now) {
        checkRequested();
        return new Refund(id, paymentId, amount, reason, RefundStatus.FAILED, retryCount, null, createdAt, now);
    }

    private void checkRequested() {
        if (status != RefundStatus.REQUESTED) {
            throw new IllegalStateException("요청 상태인 환불만 바꿀 수 있습니다: " + status);
        }
    }

    public Refund withId(long id) {
        return new Refund(id, paymentId, amount, reason, status, retryCount, refundedAt, createdAt, updatedAt);
    }

    public Long getId() {
        return id;
    }

    public long getPaymentId() {
        return paymentId;
    }

    public long getAmount() {
        return amount;
    }

    public String getReason() {
        return reason;
    }

    public RefundStatus getStatus() {
        return status;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public LocalDateTime getRefundedAt() {
        return refundedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
