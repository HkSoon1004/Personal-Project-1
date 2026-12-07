import { ANONYMOUS, loadTossPayments, type TossPaymentsWidgets } from "@tosspayments/tosspayments-sdk";
import { useQueryClient } from "@tanstack/react-query";
import { type FormEvent, type ReactNode, useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router";
import type { Application } from "../api/applications";
import { ApiError, errorMessage } from "../api/client";
import { ErrorState, LoadingState } from "../components/QueryState";
import { useApplication } from "../hooks/useApplications";
import { useAuth } from "../hooks/useAuth";
import { paymentQuoteQuery, rememberPayingApplication, usePaymentQuote, usePreparePayment } from "../hooks/usePayments";
import { seoulTimeToMillis } from "../utils/application";
import { currentPrice, formatDate, formatDateTime, formatPrice } from "../utils/course";
import NotFoundPage from "./NotFoundPage";

// U-08 결제. 원본 시안: docs/design/stitch/u_08_applications_id_pay/code.html
// 토스페이먼츠 결제위젯(주문서형)으로 결제 수단 선택 UI를 이 화면 안에 그린다.
// 금액은 서버의 미리 보기(payment-quote)로 보여 준다: 정가 → 얼리버드 → 쿠폰 (FR-EXT-02, 03).
// "결제하기"를 누르면 ① 서버에 결제 준비(자리 10분 선점) → ② 토스 결제창 → ③ /payments/success 또는 /payments/fail 로 이동한다.

/** 토스 클라이언트 키 (frontend/.env의 VITE_TOSS_CLIENT_KEY). 공개돼도 되는 키다. */
const TOSS_CLIENT_KEY = import.meta.env.VITE_TOSS_CLIENT_KEY as string | undefined;

export default function PaymentPage() {
  const applicationId = Number(useParams().applicationId);
  const { data: application, isPending, isError, error, refetch } = useApplication(applicationId);

  if (!Number.isInteger(applicationId) || applicationId <= 0) return <NotFoundPage />;
  if (isError) {
    if (error instanceof ApiError && (error.status === 403 || error.status === 404)) return <NotFoundPage />;
    return (
      <PageFrame>
        <ErrorState error={error} onRetry={() => refetch()} />
      </PageFrame>
    );
  }
  if (isPending) {
    return (
      <PageFrame>
        <LoadingState label="결제 정보를 불러오는 중이에요." />
      </PageFrame>
    );
  }

  const blocked = blockedReason(application);
  if (blocked) {
    return (
      <PageFrame>
        <section className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col items-start gap-md">
          <p className="font-body text-body text-ink">{blocked}</p>
          <Link to="/my" className="inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md hover:opacity-90">
            마이페이지로
          </Link>
        </section>
      </PageFrame>
    );
  }

  return <PaymentForm application={application} />;
}

/** 결제할 수 없는 지원서면 그 이유. 결제할 수 있으면 null */
function blockedReason({ status, paymentDueAt }: Application): string | null {
  if (status === "CONFIRMED") return "이미 결제를 마쳐 수강이 확정된 지원서예요.";
  if (status !== "ACCEPTED") return "합격 후 결제 대기 중인 지원서만 결제할 수 있어요.";
  if (paymentDueAt && Date.now() >= seoulTimeToMillis(paymentDueAt)) return "결제 기한이 지났어요.";
  return null;
}

function PageFrame({ children }: { children: ReactNode }) {
  return (
    <main className="flex-1 max-w-4xl w-full mx-auto px-lg py-xxl flex flex-col gap-xl">
      <div className="flex flex-col gap-xs">
        <span className="font-eyebrow text-eyebrow text-ink-muted">수강 확정 결제</span>
        <h1 className="font-display text-display-md-mobile md:text-display-md text-ink">결제</h1>
      </div>
      {children}
    </main>
  );
}

function PaymentForm({ application }: { application: Application }) {
  const { course, cohort } = application;
  const { member } = useAuth();
  // 적용한 쿠폰 코드. 서버가 쓸 수 있다고 확인한 코드만 들어간다.
  const [couponCode, setCouponCode] = useState<string | null>(null);
  const quote = usePaymentQuote(application.id, couponCode);
  // 미리 보기를 받기 전에는 화면에서 계산한 값(얼리버드 포함, 쿠폰 전)을 잠깐 보여 준다.
  const price = quote.data?.amount ?? currentPrice(cohort);
  const { widgets, widgetError } = useTossWidgets(price);
  const prepare = usePreparePayment();
  const [agreed, setAgreed] = useState(false);
  const [requesting, setRequesting] = useState(false);
  const [payError, setPayError] = useState<string | null>(null);

  const handlePay = async () => {
    if (!widgets) return;
    setPayError(null);
    setRequesting(true);
    try {
      // ① 서버가 주문 번호와 금액을 정하고 자리를 잡는다. 금액은 화면 값이 아니라 서버 값을 쓴다.
      const ready = await prepare.mutateAsync({ applicationId: application.id, couponCode });
      if (ready.amount !== price) {
        await widgets.setAmount({ currency: "KRW", value: ready.amount });
      }
      rememberPayingApplication(application.id);
      // ② 토스 결제창. 결제가 끝나면 토스가 성공/실패 주소로 이동시키므로 이 아래는 실행되지 않는다.
      await widgets.requestPayment({
        orderId: ready.orderId,
        orderName: ready.orderName,
        successUrl: `${window.location.origin}/payments/success`,
        failUrl: `${window.location.origin}/payments/fail`,
        customerEmail: member?.email,
        customerName: member?.name,
      });
    } catch (error) {
      setPayError(payErrorMessage(error));
    } finally {
      setRequesting(false);
    }
  };

  // 금액 미리 보기를 받은 뒤에만 결제할 수 있다 (화면 금액과 결제 금액이 어긋나지 않게).
  const canPay = widgets !== null && agreed && !requesting && quote.isSuccess;

  return (
    <PageFrame>
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-xl items-start">
        <div className="lg:col-span-7 flex flex-col gap-lg">
          {/* 1. 주문 정보 */}
          <section className="bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-sm">
            <span className="font-caption text-caption text-ink-muted">주문 정보</span>
            <h2 className="font-card text-card-title text-ink">{course.title} · {cohort.generation}기</h2>
            <p className="font-body text-body-sm text-ink-muted tabular-nums">
              교육 기간 {formatDate(cohort.startDate)} ~ {formatDate(cohort.endDate)}
            </p>
            <p className="font-caption text-caption text-ink-muted pt-xs border-t border-hairline-soft">
              결제 버튼을 누르면 자리가 10분 동안 유지되며 결제창이 열립니다. 10분 안에 결제를 마쳐 주세요.
            </p>
          </section>

          {/* 2. 쿠폰 */}
          <CouponSection
            applicationId={application.id}
            appliedCode={couponCode}
            appliedName={quote.data?.couponName ?? null}
            onApply={setCouponCode}
          />

          {/* 3. 결제 수단: 토스 결제위젯이 이 자리에 그려진다. */}
          <section className="bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-sm">
            <span className="font-caption text-caption text-ink-muted">결제 수단</span>
            {widgetError ? (
              <p role="alert" className="font-body text-body-sm text-semantic-error">{widgetError}</p>
            ) : (
              !widgets && <p className="font-body text-body-sm text-ink-muted">결제 수단을 불러오는 중이에요.</p>
            )}
            <div id="payment-method" />
            <div id="agreement" />
            <p className="font-caption text-caption text-ink-tertiary">
              테스트 결제라 실제로 돈이 빠져나가지 않아요.
            </p>
          </section>

          {/* 4. 환불 규정 */}
          <section className="bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-md">
            <span className="font-caption text-caption text-ink-muted">환불 규정</span>
            <p className="font-body text-body-sm text-ink-muted">
              개강 전 전액 환불 · 총 교육 기간 1/3 경과 전 2/3 환불 · 1/2 경과 전 1/2 환불 · 이후 환불 없음
            </p>
            <label className="flex items-start gap-sm pt-xs border-t border-hairline-soft cursor-pointer">
              <input
                type="checkbox"
                checked={agreed}
                onChange={(event) => setAgreed(event.target.checked)}
                className="mt-xxs rounded-xs border-hairline text-primary focus:ring-primary"
              />
              <span className="font-body text-body-sm text-ink">위 환불 규정을 확인했으며 이에 동의합니다 (필수)</span>
            </label>
          </section>
        </div>

        {/* 5. 결제 금액 요약 */}
        <aside className="lg:col-span-5 bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-lg">
          <h2 className="font-card text-card-title text-ink">결제 금액</h2>
          <div className="flex flex-col gap-sm pb-md border-b border-hairline-soft">
            <div className="flex items-center justify-between">
              <span className="font-body text-body-sm text-ink-muted">수강료</span>
              <span className="font-body text-body text-ink tabular-nums">{formatPrice(quote.data?.regularPrice ?? cohort.price)}</span>
            </div>
            {quote.data && quote.data.earlyBirdDiscount > 0 && (
              <div className="flex items-center justify-between gap-sm">
                <span className="font-body text-body-sm text-ink-muted">
                  얼리버드 할인
                  {quote.data.earlyBirdEndAt && (
                    <span className="block font-caption text-caption text-ink-tertiary tabular-nums">
                      {formatDateTime(quote.data.earlyBirdEndAt)}까지
                    </span>
                  )}
                </span>
                <span className="font-body text-body text-ink tabular-nums">-{formatPrice(quote.data.earlyBirdDiscount)}</span>
              </div>
            )}
            <div className="flex items-center justify-between">
              <span className="font-body text-body-sm text-ink-muted">쿠폰 할인</span>
              <span className="font-body text-body text-ink tabular-nums">-{formatPrice(quote.data?.couponDiscount ?? 0)}</span>
            </div>
          </div>
          <div className="flex items-baseline justify-between">
            <span className="font-button text-button text-ink">최종 결제 금액</span>
            <span className="font-headline text-headline text-ink tabular-nums shrink-0 whitespace-nowrap">{formatPrice(price)}</span>
          </div>
          {quote.isError && (
            <p role="alert" className="font-caption text-caption text-semantic-error">
              결제 금액을 불러오지 못했어요. {errorMessage(quote.error)}
            </p>
          )}
          <button
            type="button"
            onClick={handlePay}
            disabled={!canPay}
            className="w-full inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-12 rounded-md hover:opacity-90 disabled:opacity-60 disabled:cursor-not-allowed"
          >
            <span>{requesting ? "결제창을 여는 중..." : `${formatPrice(price)} 결제하기`}</span>
          </button>
          {!agreed && widgets && (
            <p className="font-caption text-caption text-ink-muted">환불 규정에 동의하면 결제할 수 있어요.</p>
          )}
          {payError && <p role="alert" className="font-caption text-caption text-semantic-error">{payError}</p>}
        </aside>
      </div>
    </PageFrame>
  );
}

/**
 * 토스 결제위젯을 불러와 #payment-method, #agreement 자리에 그린다.
 *
 * 개발 모드(StrictMode)에서는 화면이 두 번 그려지는데, 위젯을 두 번 그리면 같은 자리에 겹쳐 그려진다.
 * 그래서 ref로 한 번만 실행되게 막는다. 금액(쿠폰 적용 등)이 바뀌면 그려 둔 위젯의 금액만 바꾼다.
 */
function useTossWidgets(amount: number) {
  const [widgets, setWidgets] = useState<TossPaymentsWidgets | null>(null);
  const [widgetError, setWidgetError] = useState<string | null>(
    TOSS_CLIENT_KEY ? null : "결제 설정이 되어 있지 않아요. (VITE_TOSS_CLIENT_KEY 없음)",
  );
  const started = useRef(false);

  useEffect(() => {
    if (started.current || !TOSS_CLIENT_KEY) return;
    started.current = true;
    const clientKey = TOSS_CLIENT_KEY;

    (async () => {
      try {
        const tossPayments = await loadTossPayments(clientKey);
        // 비회원 결제(ANONYMOUS): 카드 정보 저장 같은 회원 기능을 쓰지 않으므로 고객 키를 따로 만들지 않는다.
        const created = tossPayments.widgets({ customerKey: ANONYMOUS });
        await created.setAmount({ currency: "KRW", value: amount });
        await Promise.all([
          created.renderPaymentMethods({ selector: "#payment-method", variantKey: "DEFAULT" }),
          created.renderAgreement({ selector: "#agreement", variantKey: "AGREEMENT" }),
        ]);
        setWidgets(created);
      } catch (error) {
        console.error("토스 결제위젯을 불러오지 못함", error);
        setWidgetError("결제 수단을 불러오지 못했어요. 새로고침해 주세요.");
      }
    })();
    // 위젯은 처음 금액으로 한 번만 그린다. 이후 금액 변경은 아래 effect가 맡는다.
  }, []);

  useEffect(() => {
    if (!widgets) return;
    widgets.setAmount({ currency: "KRW", value: amount }).catch((error) => {
      console.error("결제 금액을 바꾸지 못함", error);
    });
  }, [widgets, amount]);

  return { widgets, widgetError };
}

/**
 * 쿠폰 코드 입력 (FR-EXT-03). "적용"을 누르면 서버의 금액 미리 보기로 쓸 수 있는 쿠폰인지 확인하고,
 * 쓸 수 있으면 그 코드를 결제에 넘긴다. 쿠폰은 결제 승인 때 사용 처리된다.
 */
function CouponSection({
  applicationId,
  appliedCode,
  appliedName,
  onApply,
}: {
  applicationId: number;
  appliedCode: string | null;
  appliedName: string | null;
  onApply: (code: string | null) => void;
}) {
  const queryClient = useQueryClient();
  const [input, setInput] = useState("");
  const [checking, setChecking] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const apply = async (event: FormEvent) => {
    event.preventDefault();
    const code = input.trim().toUpperCase();
    if (!code) {
      setError("쿠폰 코드를 입력해 주세요.");
      return;
    }
    setChecking(true);
    setError(null);
    try {
      await queryClient.fetchQuery(paymentQuoteQuery(applicationId, code));
      onApply(code);
      setInput("");
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setChecking(false);
    }
  };

  return (
    <section className="bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-sm">
      <span className="font-caption text-caption text-ink-muted">쿠폰</span>
      {appliedCode ? (
        <div className="flex items-center justify-between gap-sm">
          <p className="font-body text-body-sm text-ink">
            <span className="font-button text-button">{appliedCode}</span>
            {appliedName && <span className="text-ink-muted"> · {appliedName}</span>}
          </p>
          <button
            type="button"
            onClick={() => onApply(null)}
            className="font-caption text-caption text-ink-muted underline hover:text-ink whitespace-nowrap"
          >
            적용 취소
          </button>
        </div>
      ) : (
        <form onSubmit={apply} className="flex gap-sm" noValidate>
          <input
            aria-label="쿠폰 코드"
            value={input}
            onChange={(event) => setInput(event.target.value)}
            placeholder="쿠폰 코드 입력"
            maxLength={20}
            className="flex-1 min-w-0 bg-canvas border border-hairline rounded-md px-sm py-xs min-h-10 font-body text-body-sm text-ink uppercase placeholder:normal-case placeholder:text-ink-tertiary focus:border-ink focus:ring-0"
          />
          <button
            type="submit"
            disabled={checking}
            className="inline-flex items-center justify-center border border-hairline text-ink font-button text-button px-md py-xs min-h-10 rounded-md hover:bg-surface-2 disabled:opacity-60"
          >
            {checking ? "확인 중…" : "적용"}
          </button>
        </form>
      )}
      {error && <p role="alert" className="font-caption text-caption text-semantic-error">{error}</p>}
      <p className="font-caption text-caption text-ink-tertiary">쿠폰은 한 사람이 한 번만 쓸 수 있어요.</p>
    </section>
  );
}

/** 결제 요청 중 오류 문구. 사용자가 결제창을 닫은 경우는 오류로 보지 않는다. */
function payErrorMessage(error: unknown): string | null {
  if (error instanceof ApiError) return error.message;
  const code = typeof error === "object" && error !== null && "code" in error ? String(error.code) : "";
  if (code === "USER_CANCEL") return null;
  if (error instanceof Error && error.message) return error.message;
  return "결제창을 열지 못했어요. 잠시 후 다시 시도해 주세요.";
}
