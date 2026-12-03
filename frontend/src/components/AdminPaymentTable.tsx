import type { AdminPayment } from "../api/admin";
import { formatDate, formatPrice } from "../utils/course";
import { PAYMENT_DISPLAY_LABEL, paymentDisplayStatus } from "../utils/payment";

// 결제 목록 표. A-05 결제·환불 관리(detailed)와 A-01 대시보드의 "최근 결제"가 함께 쓴다.

const th = "px-lg py-sm font-caption text-caption text-ink-muted";
const td = "px-lg py-md font-body text-body-sm";

type Props = {
  payments: AdminPayment[];
  emptyMessage: string;
  /** true면 상태·환불액 열까지 보여 준다 (A-05) */
  detailed?: boolean;
};

export default function AdminPaymentTable({ payments, emptyMessage, detailed = false }: Props) {
  if (payments.length === 0) {
    return (
      <div className="bg-surface-1 border border-hairline rounded-xl p-xl">
        <p className="font-body text-body-sm text-ink-muted">{emptyMessage}</p>
      </div>
    );
  }

  return (
    <div className="bg-surface-1 border border-hairline rounded-xl overflow-x-auto">
      <table className="w-full text-left border-collapse whitespace-nowrap">
        <thead>
          <tr className="border-b border-hairline bg-canvas">
            <th className={th}>주문번호</th>
            <th className={th}>결제일</th>
            <th className={th}>회원</th>
            <th className={th}>과정·기수</th>
            <th className={th}>금액</th>
            {detailed && (
              <>
                <th className={th}>상태</th>
                <th className={th}>환불액</th>
              </>
            )}
          </tr>
        </thead>
        <tbody className="divide-y divide-hairline-soft">
          {payments.map((p) => {
            const display = paymentDisplayStatus(p.status, p.refund);
            const refundDone = p.refund?.status === "DONE";
            return (
              <tr key={p.paymentId}>
                <td className="px-lg py-md font-mono text-mono text-ink tabular-nums">{p.orderId}</td>
                <td className={`${td} text-ink-muted tabular-nums`}>{p.approvedAt ? formatDate(p.approvedAt) : "-"}</td>
                <td className={`${td} text-ink`}>
                  {p.member.name} <span className="text-ink-muted">({p.member.loginId})</span>
                </td>
                <td className={`${td} text-ink`}>{p.orderName}</td>
                <td className={`${td} text-ink tabular-nums`}>{formatPrice(p.amount)}</td>
                {detailed && (
                  <>
                    <td className={`px-lg py-md font-caption text-caption ${display === "REFUND_FAILED" ? "text-semantic-error" : "text-ink"}`}>
                      {PAYMENT_DISPLAY_LABEL[display]}
                    </td>
                    <td className={`${td} tabular-nums`}>
                      {p.refund ? (
                        <div className="flex flex-col">
                          <span className={refundDone ? "text-ink" : "text-ink-muted"}>{formatPrice(p.refund.amount)}</span>
                          <span className="font-caption text-caption text-ink-muted">{p.refund.reason}</span>
                        </div>
                      ) : (
                        <span className="text-ink-muted">-</span>
                      )}
                    </td>
                  </>
                )}
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
