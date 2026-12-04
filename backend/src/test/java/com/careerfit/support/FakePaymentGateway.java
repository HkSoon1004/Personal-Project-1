package com.careerfit.support;

import com.careerfit.payment.gateway.PaymentGateway;
import com.careerfit.payment.gateway.PaymentGatewayException;
import com.careerfit.payment.gateway.PgApproval;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 테스트용 가짜 PG. 실제로 토스를 부르지 않고, 받은 요청을 기록해 두었다가 테스트가 확인한다.
 * failNextConfirm으로 "카드사 거절", "응답 없음" 같은 상황을 만들 수 있다.
 */
public class FakePaymentGateway implements PaymentGateway {

    public static final LocalDateTime APPROVED_AT = LocalDateTime.of(2026, 12, 3, 10, 0, 5);

    public record ConfirmCall(String paymentKey, String orderId, long amount) {
    }

    public record CancelCall(String paymentKey, String reason, Long cancelAmount, String idempotencyKey) {
    }

    private final List<ConfirmCall> confirmCalls = new CopyOnWriteArrayList<>();
    private final List<CancelCall> cancelCalls = new CopyOnWriteArrayList<>();
    private volatile PaymentGatewayException nextConfirmFailure;
    private volatile Runnable onConfirm;
    private volatile PaymentGatewayException nextCancelFailure;
    private volatile int cancelFailuresLeft;

    @Override
    public PgApproval confirm(String paymentKey, String orderId, long amount) {
        confirmCalls.add(new ConfirmCall(paymentKey, orderId, amount));
        Runnable hook = onConfirm;
        if (hook != null) {
            onConfirm = null;
            hook.run();
        }
        PaymentGatewayException failure = nextConfirmFailure;
        if (failure != null) {
            nextConfirmFailure = null;
            throw failure;
        }
        return new PgApproval(paymentKey, "카드", APPROVED_AT);
    }

    @Override
    public void cancel(String paymentKey, String reason, Long cancelAmount, String idempotencyKey) {
        cancelCalls.add(new CancelCall(paymentKey, reason, cancelAmount, idempotencyKey));
        PaymentGatewayException failure = nextCancelFailure;
        if (failure != null && cancelFailuresLeft > 0) {
            if (--cancelFailuresLeft == 0) {
                nextCancelFailure = null;
            }
            throw failure;
        }
    }

    /** 다음 승인 요청을 처리하는 도중에 할 일 (예: 그사이 스케줄러가 도는 상황 만들기) */
    public void onConfirm(Runnable action) {
        this.onConfirm = action;
    }

    /** 다음 취소 요청 한 번을 실패시킨다. */
    public void failNextCancel(PaymentGatewayException failure) {
        failNextCancels(1, failure);
    }

    /** 다음 취소 요청 times번을 실패시킨다 (환불 재시도 테스트). */
    public void failNextCancels(int times, PaymentGatewayException failure) {
        this.cancelFailuresLeft = times;
        this.nextCancelFailure = failure;
    }

    /** 다음 승인 요청 한 번을 실패시킨다. */
    public void failNextConfirm(PaymentGatewayException failure) {
        this.nextConfirmFailure = failure;
    }

    public List<ConfirmCall> confirmCalls() {
        return confirmCalls;
    }

    public List<CancelCall> cancelCalls() {
        return cancelCalls;
    }
}
