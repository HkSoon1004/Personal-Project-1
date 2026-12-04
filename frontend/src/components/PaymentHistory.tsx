import { type FormEvent, useState } from "react";
import { errorMessage } from "../api/client";
import type { MyPayment } from "../api/payments";
import { useMyPayments, useRefund } from "../hooks/usePayments";
import { formatDateTime, formatPrice } from "../utils/course";
import { memberPaymentLabel, paymentDisplayStatus } from "../utils/payment";
import { ErrorState, LoadingState } from "./QueryState";

// U-07 마이페이지의 결제·환불 내역 (FR-APP-04, FR-RFD-01). 결제 완료 건에는 환불 요청 버튼이 있다.

export default function PaymentHistory() {
  const { data: payments, isPending, isError, error, refetch } = useMyPayments();

  if (isPending) return <LoadingState label="결제 내역을 불러오는 중이에요." />;
  if (isError) return <ErrorState error={error} onRetry={() => refetch()} />;

  if (payments.length === 0) {
    return (
      <div className="bg-surface-1 border border-hairline rounded-xl p-xl">
        <p className="font-body text-body-sm text-ink-muted">결제 내역이 없어요.</p>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-md">
      {payments.map((payment) => (
        <PaymentCard key={payment.paymentId} payment={payment} />
      ))}
    </div>
  );
}

function PaymentCard({ payment }: { payment: MyPayment }) {
  const { status, orderName, amount, approvedAt, method, orderId, refund } = payment;
  const refunded = status !== "DONE";

  return (
    <article className={`${refunded ? "bg-surface-2" : "bg-surface-1"} border border-hairline rounded-lg p-lg flex flex-col gap-md`}>
      <div className="flex flex-wrap items-center justify-between gap-xs">
        <h3 className={`font-card text-card-title ${refunded ? "text-ink-muted" : "text-ink"}`}>{orderName}</h3>
        <span className="font-caption text-caption bg-surface-2 text-ink px-xs py-xxs rounded-xs">
          {memberPaymentLabel(paymentDisplayStatus(status, refund))}
        </span>
      </div>

      <dl className="grid grid-cols-1 sm:grid-cols-2 gap-x-lg gap-y-xs">
        <Row label="결제 금액" value={formatPrice(amount)} />
        {approvedAt && <Row label="결제 일시" value={formatDateTime(approvedAt)} />}
        {method && <Row label="결제 수단" value={method} />}
        <Row label="주문번호" value={orderId} mono />
        {refund?.status === "DONE" && (
          <>
            <Row label="환불 금액" value={formatPrice(refund.amount)} />
            <Row label="환불 사유" value={refund.reason} />
            {refund.refundedAt && <Row label="환불 일시" value={formatDateTime(refund.refundedAt)} />}
          </>
        )}
      </dl>

      {status === "DONE" && <RefundArea payment={payment} />}
    </article>
  );
}

function Row({ label, value, mono = false }: { label: string; value: string; mono?: boolean }) {
  return (
    <div className="flex items-center justify-between gap-md min-w-0">
      <dt className="font-body text-body-sm text-ink-muted shrink-0">{label}</dt>
      <dd className={`${mono ? "font-mono text-mono" : "font-body text-body-sm"} text-ink tabular-nums truncate`}>{value}</dd>
    </div>
  );
}

/** 결제 완료 건의 환불 영역: 지금 환불하면 얼마인지 보여 주고, 사유를 받아 환불을 요청한다. */
function RefundArea({ payment }: { payment: MyPayment }) {
  const { paymentId, refundableAmount, refundRule, refund } = payment;
  const refundMutation = useRefund();
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState("");
  const refundable = (refundableAmount ?? 0) > 0;
  // 환불을 요청했는데 결제사 오류로 아직 끝나지 않음: 서버가 자동으로 다시 시도한다 (FR-RFD-05)
  const inProgress = refund?.status === "FAILED" || refund?.status === "REQUESTED";

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    refundMutation.mutate({ paymentId, reason: reason.trim() });
  };

  if (inProgress && refund) {
    return (
      <div className="flex flex-col gap-xxs pt-md border-t border-hairline-soft">
        <span className="font-body text-body-sm text-ink">
          <strong className="font-button tabular-nums">{formatPrice(refund.amount)}</strong> 환불을 처리하고 있어요.
        </span>
        <span className="font-caption text-caption text-ink-muted">
          결제사 사정으로 처리가 늦어지고 있어 자동으로 다시 시도하고 있어요. 따로 요청하지 않아도 돼요.
        </span>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-sm pt-md border-t border-hairline-soft">
      <div className="flex flex-wrap items-center justify-between gap-sm">
        <div className="flex flex-col gap-xxs">
          <span className="font-caption text-caption text-ink-muted">{refundRule}</span>
          {refundable ? (
            <span className="font-body text-body-sm text-ink">
              지금 환불하면 <strong className="font-button tabular-nums">{formatPrice(refundableAmount ?? 0)}</strong>을 돌려받아요.
            </span>
          ) : (
            <span className="font-body text-body-sm text-ink-muted">환불 규정상 지금은 환불할 수 없어요.</span>
          )}
        </div>
        {refundable && !open && (
          <button
            type="button"
            onClick={() => setOpen(true)}
            className="inline-flex items-center justify-center bg-surface-1 text-ink border border-hairline font-button text-button px-md py-sm min-h-10 rounded-md hover:bg-surface-2"
          >
            환불 요청
          </button>
        )}
      </div>

      {open && (
        <form onSubmit={handleSubmit} className="flex flex-col gap-sm bg-canvas border border-hairline-soft rounded-md p-md">
          <label htmlFor={`refund-reason-${paymentId}`} className="font-caption text-caption text-ink-muted">
            환불 사유 (선택)
          </label>
          <input
            id={`refund-reason-${paymentId}`}
            type="text"
            value={reason}
            maxLength={255}
            onChange={(event) => setReason(event.target.value)}
            placeholder="예: 개인 사정"
            className="bg-surface-1 border border-hairline rounded-md px-sm py-sm font-body text-body-sm text-ink focus:border-ink focus:ring-0"
          />
          <p className="font-body text-body-sm text-ink">
            {formatPrice(refundableAmount ?? 0)}을 환불하고 수강을 취소할까요? 환불하면 이 기수에 다시 지원할 수 없어요.
          </p>
          <div className="flex flex-wrap gap-sm">
            <button
              type="submit"
              disabled={refundMutation.isPending}
              className="inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md hover:opacity-90 disabled:opacity-60 disabled:cursor-not-allowed"
            >
              {refundMutation.isPending ? "환불 처리 중..." : "환불하기"}
            </button>
            <button
              type="button"
              onClick={() => setOpen(false)}
              disabled={refundMutation.isPending}
              className="inline-flex items-center justify-center bg-surface-1 text-ink border border-hairline font-button text-button px-md py-sm min-h-10 rounded-md hover:bg-surface-2 disabled:opacity-60"
            >
              닫기
            </button>
          </div>
          {refundMutation.isError && (
            <p role="alert" className="font-caption text-caption text-semantic-error">{errorMessage(refundMutation.error)}</p>
          )}
        </form>
      )}
    </div>
  );
}
