import { type ReactNode } from "react";
import { useSearchParams } from "react-router";
import type { AdminPayments } from "../../api/admin";
import { ErrorState, LoadingState } from "../../components/QueryState";
import { useAdminCohorts, useAdminPayments } from "../../hooks/useAdmin";
import { formatPrice } from "../../utils/course";
import { PAYMENT_DISPLAY_LABEL, paymentDisplayStatus, type PaymentDisplayStatus } from "../../utils/payment";
import AdminPaymentTable from "../../components/AdminPaymentTable";

// A-05 결제·환불 관리 (FR-ADM-05). 원본 시안: docs/design/stitch/a_05_admin_payments/code.html
// - 기수 필터는 서버(?cohortId=)로, 상태 필터는 받은 목록을 화면에서 거른다. 둘 다 주소에 남겨 새로고침해도 유지된다.
// - 시안의 기간 입력은 만들지 않았다. 1차에는 결제 건수가 적어 기수·상태 필터로 충분하다.

const STATUS_OPTIONS: PaymentDisplayStatus[] = [
  "DONE",
  "PARTIAL_CANCELED",
  "CANCELED",
  "REFUND_PENDING",
  "REFUND_ACTION_NEEDED",
];

const isDisplayStatus = (value: string | null): value is PaymentDisplayStatus =>
  STATUS_OPTIONS.some((status) => status === value);

const selectClass =
  "bg-surface-1 border border-hairline rounded-md px-sm py-xs min-h-10 font-body text-body-sm text-ink focus:border-ink focus:ring-0";

export default function AdminPaymentsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const cohortParam = Number(searchParams.get("cohortId"));
  const cohortId = Number.isInteger(cohortParam) && cohortParam > 0 ? cohortParam : undefined;
  const statusParam = searchParams.get("status");
  const status = isDisplayStatus(statusParam) ? statusParam : undefined;

  const cohorts = useAdminCohorts({});
  const query = useAdminPayments(cohortId);

  const changeFilter = (key: "cohortId" | "status", value: string) => {
    const next = new URLSearchParams(searchParams);
    if (value) next.set(key, value);
    else next.delete(key);
    setSearchParams(next, { replace: true });
  };

  return (
    <PageShell>
      <h1 className="font-display text-display-md-mobile md:text-display-md text-ink">결제·환불 관리</h1>

      {/* 1. 필터 */}
      <div className="flex flex-wrap items-center gap-sm">
        <select
          aria-label="기수 필터"
          value={cohortId ?? ""}
          onChange={(e) => changeFilter("cohortId", e.target.value)}
          className={selectClass}
        >
          <option value="">전체 기수</option>
          {cohorts.data?.map((c) => (
            <option key={c.id} value={c.id}>
              {c.courseTitle} {c.generation}기
            </option>
          ))}
        </select>
        <select
          aria-label="상태 필터"
          value={status ?? ""}
          onChange={(e) => changeFilter("status", e.target.value)}
          className={selectClass}
        >
          <option value="">전체 상태</option>
          {STATUS_OPTIONS.map((s) => (
            <option key={s} value={s}>
              {PAYMENT_DISPLAY_LABEL[s]}
            </option>
          ))}
        </select>
      </div>

      {query.isPending && <LoadingState label="결제 내역을 불러오는 중이에요." />}
      {query.isError && <ErrorState error={query.error} onRetry={() => query.refetch()} />}
      {query.data && <PaymentsContent data={query.data} status={status} />}
    </PageShell>
  );
}

function PaymentsContent({ data, status }: { data: AdminPayments; status?: PaymentDisplayStatus }) {
  const { summary } = data;
  const payments = status
    ? data.payments.filter((p) => paymentDisplayStatus(p.status, p.refund) === status)
    : data.payments;

  // 합계는 상태 필터와 상관없이 고른 기수 전체 기준이다.
  const items = [
    { label: "결제 건수", value: `${summary.paymentCount}건` },
    { label: "결제액", value: formatPrice(summary.paidAmount) },
    { label: "환불액", value: formatPrice(summary.refundedAmount) },
    { label: "결제액 - 환불액", value: formatPrice(summary.netAmount) },
  ];

  return (
    <>
      {/* 2. 합계 */}
      <section className="grid grid-cols-2 lg:grid-cols-4 gap-md">
        {items.map((item) => (
          <div key={item.label} className="bg-surface-1 border border-hairline rounded-lg p-lg flex flex-col gap-xs">
            <span className="font-caption text-caption text-ink-muted">{item.label}</span>
            <span className="font-headline text-headline text-ink tabular-nums">{item.value}</span>
          </div>
        ))}
      </section>

      {/* 3. 결제 목록 */}
      <AdminPaymentTable
        payments={payments}
        emptyMessage={status ? "이 상태의 결제가 없어요." : "결제 내역이 없어요."}
        detailed
      />
    </>
  );
}

function PageShell({ children }: { children: ReactNode }) {
  return <main className="flex-1 p-md md:p-xl flex flex-col gap-xl min-w-0">{children}</main>;
}
