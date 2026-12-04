package com.careerfit.refund.domain;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 환불 (refund 테이블). 결제 한 건에 대한 환불 요청 한 번이 환불 한 건이다.
 * 상태는 complete, fail, retry 메서드로만 바뀐다.
 *
 * <pre>
 * REQUESTED → DONE | FAILED
 * FAILED    → REQUESTED (다시 시도, retryCount + 1)
 * </pre>
 *
 * 환불 재시도 (FR-RFD-05): PG 취소가 실패하면 FAILED로 두고, 스케줄러가 5분 간격으로 최대 3번 자동으로 다시 시도한다.
 * 3번 모두 실패하면 관리자 화면에 "처리 필요"로 보이고, 관리자가 직접 다시 시도할 수 있다.
 * 환불액은 처음 요청할 때 정한 금액을 그대로 쓴다 (다시 시도하는 날 환불 규정이 바뀌어도 금액은 같다).
 */
public class Refund {

    /** 자동 재시도 최대 횟수 */
    public static final int MAX_AUTO_RETRIES = 3;

    /** 실패 후 다음 자동 재시도까지 기다리는 시간 */
    public static final Duration RETRY_INTERVAL = Duration.ofMinutes(5);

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

    /** PG 취소 실패. 실패한 시각(updatedAt)부터 RETRY_INTERVAL 뒤에 자동으로 다시 시도한다. */
    public Refund fail(LocalDateTime now) {
        checkRequested();
        return new Refund(id, paymentId, amount, reason, RefundStatus.FAILED, retryCount, null, createdAt, now);
    }

    /** 실패한 환불을 다시 시도한다 (자동·관리자 모두). 재시도 횟수를 하나 늘리고 요청 상태로 돌린다. */
    public Refund retry(LocalDateTime now) {
        if (status != RefundStatus.FAILED) {
            throw new IllegalStateException("실패한 환불만 다시 시도할 수 있습니다: " + status);
        }
        return new Refund(id, paymentId, amount, reason, RefundStatus.REQUESTED, retryCount + 1, null, createdAt, now);
    }

    /** 아직 끝나지 않은 환불인지 (요청 중이거나 실패해서 다시 시도를 기다리는 중). 이때는 같은 결제에 새 환불을 받지 않는다. */
    public boolean isInProgress() {
        return status == RefundStatus.REQUESTED || status == RefundStatus.FAILED;
    }

    /** 지금 자동으로 다시 시도할 차례인지: 실패했고, 자동 재시도 횟수가 남았고, 실패 후 RETRY_INTERVAL이 지났을 때 */
    public boolean isAutoRetryDue(LocalDateTime now) {
        return status == RefundStatus.FAILED
                && retryCount < MAX_AUTO_RETRIES
                && !now.isBefore(updatedAt.plus(RETRY_INTERVAL));
    }

    /** 자동 재시도를 모두 실패해서 관리자가 처리해야 하는지 */
    public boolean needsManualAction() {
        return status == RefundStatus.FAILED && retryCount >= MAX_AUTO_RETRIES;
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
