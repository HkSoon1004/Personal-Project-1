import { type ReactNode, useEffect, useRef } from "react";
import { Link, useSearchParams } from "react-router";
import { ApiError } from "../api/client";
import type { Payment } from "../api/payments";
import { LoadingState } from "../components/QueryState";
import { payingApplicationId, useConfirmPayment } from "../hooks/usePayments";
import { formatDateTime, formatPrice } from "../utils/course";

type PaymentResultPageProps = {
  result: "success" | "fail";
};

// U-09 결제 결과. 원본 시안: docs/design/stitch/u_09_payments_success_fail/code.html
// 시안은 성공·실패를 한 화면에 나란히 그렸다. 실제로는 경로(/payments/success, /payments/fail)에 따라 하나만 보여 준다.
//
// 토스 결제창이 끝나면 이 주소로 돌아온다.
// - 성공: /payments/success?paymentType=NORMAL&orderId=...&paymentKey=...&amount=...
//   아직 결제가 끝난 게 아니다. 이 값으로 서버에 승인을 요청해야 결제가 완료된다.
// - 실패: /payments/fail?code=...&message=...&orderId=...
export default function PaymentResultPage({ result }: PaymentResultPageProps) {
  return (
    <main className="flex-1 max-w-[640px] w-full mx-auto px-lg py-xxl">
      {result === "success" ? <PaymentSuccess /> : <PaymentFailFromToss />}
    </main>
  );
}

function PaymentSuccess() {
  const [params] = useSearchParams();
  const paymentKey = params.get("paymentKey");
  const orderId = params.get("orderId");
  const amount = Number(params.get("amount"));
  const valid = Boolean(paymentKey && orderId) && Number.isInteger(amount) && amount > 0;

  const confirm = useConfirmPayment();
  const { mutate } = confirm;
  // 개발 모드(StrictMode)에서 두 번 실행되지 않게 막는다. 두 번 보내도 서버가 같은 결과를 주지만(멱등) 요청을 아낀다.
  const requested = useRef(false);

  useEffect(() => {
    if (!valid || requested.current) return;
    requested.current = true;
    mutate({ paymentKey: paymentKey!, orderId: orderId!, amount });
  }, [valid, paymentKey, orderId, amount, mutate]);

  if (!valid) {
    return <PaymentFail message="결제 정보가 올바르지 않아요. 마이페이지에서 다시 결제해 주세요." />;
  }
  if (confirm.isError) {
    const error = confirm.error;
    return (
      <PaymentFail
        message={error instanceof ApiError ? error.message : "결제를 확인하지 못했어요."}
        code={error instanceof ApiError ? error.code : undefined}
      />
    );
  }
  if (!confirm.data) {
    return <LoadingState label="결제를 확인하는 중이에요. 이 화면을 닫지 마세요." />;
  }
  return <PaymentDone payment={confirm.data} />;
}

function PaymentDone({ payment }: { payment: Payment }) {
  return (
    <section className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-lg">
      <div className="flex flex-col gap-sm">
        <div className="w-10 h-10 rounded-full bg-primary text-on-primary inline-flex items-center justify-center">
          <span className="material-symbols-outlined text-subhead" aria-hidden="true">check</span>
        </div>
        <h1 className="font-headline text-headline text-ink">결제가 완료되었습니다</h1>
        <p className="font-body text-body text-ink-muted">
          {payment.orderName} 수강이 확정되었습니다. 개강 안내는 이메일로 드립니다.
        </p>
      </div>

      <div className="bg-canvas rounded-lg p-lg flex flex-col gap-sm border border-hairline-soft">
        <Row label="주문번호">
          <span className="font-mono text-mono text-ink break-all text-right">{payment.orderId}</span>
        </Row>
        <Row label="결제 금액">
          <span className="font-button text-button text-ink tabular-nums">{formatPrice(payment.amount)}</span>
        </Row>
        {payment.approvedAt && (
          <Row label="결제 일시">
            <span className="font-body text-body-sm text-ink tabular-nums">{formatDateTime(payment.approvedAt)}</span>
          </Row>
        )}
        {payment.method && (
          <Row label="결제 수단">
            <span className="font-body text-body-sm text-ink">{payment.method}</span>
          </Row>
        )}
      </div>

      <div className="flex flex-wrap items-center gap-sm pt-xs">
        <Link to="/my" className="inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md hover:opacity-90">
          <span>마이페이지</span>
        </Link>
        <Link to="/" className="inline-flex items-center justify-center bg-surface-1 text-ink border border-hairline font-button text-button px-md py-sm min-h-10 rounded-md hover:bg-surface-2">
          <span>메인으로</span>
        </Link>
      </div>
    </section>
  );
}

function Row({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex items-center justify-between gap-md">
      <span className="font-body text-body-sm text-ink-muted shrink-0">{label}</span>
      {children}
    </div>
  );
}

/** 토스 결제창에서 실패·취소하고 돌아온 경우 */
function PaymentFailFromToss() {
  const [params] = useSearchParams();
  const code = params.get("code") ?? undefined;
  const message =
    code === "PAY_PROCESS_CANCELED"
      ? "결제를 취소했어요."
      : (params.get("message") ?? "결제를 완료하지 못했어요.");
  return (
    <PaymentFail
      message={message}
      code={code === "PAY_PROCESS_CANCELED" ? undefined : code}
      note="잡아 둔 자리는 10분 동안 유지돼요. 그 안에 다시 결제하면 같은 자리로 이어서 결제할 수 있어요."
    />
  );
}

function PaymentFail({ message, code, note }: { message: string; code?: string; note?: string }) {
  const applicationId = payingApplicationId();
  const retryTo = applicationId ? `/applications/${applicationId}/pay` : "/my";

  return (
    <section className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-lg">
      <div className="flex flex-col gap-sm">
        <div className="w-10 h-10 rounded-full bg-surface-2 text-semantic-error inline-flex items-center justify-center">
          <span className="material-symbols-outlined text-subhead" aria-hidden="true">error</span>
        </div>
        <h1 className="font-headline text-headline text-ink">결제에 실패했습니다</h1>
        <p className="font-body text-body text-ink-muted text-balance">{message}</p>
        {note && <p className="font-body text-body-sm text-ink-muted text-balance">{note}</p>}
      </div>

      {code && (
        <div className="bg-canvas rounded-lg p-lg flex flex-col gap-xs border border-hairline-soft">
          <span className="font-caption text-caption text-ink-muted">오류 코드</span>
          <span className="font-mono text-mono text-ink">{code}</span>
        </div>
      )}

      <div className="flex flex-wrap items-center gap-sm pt-xs">
        <Link to={retryTo} className="inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md hover:opacity-90">
          <span>다시 결제하기</span>
        </Link>
        <Link to="/my" className="inline-flex items-center justify-center bg-surface-1 text-ink border border-hairline font-button text-button px-md py-sm min-h-10 rounded-md hover:bg-surface-2">
          <span>마이페이지</span>
        </Link>
      </div>
    </section>
  );
}
