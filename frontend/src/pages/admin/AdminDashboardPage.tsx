import { type ReactNode } from "react";
import { Link } from "react-router";
import type { Dashboard } from "../../api/admin";
import AdminPaymentTable from "../../components/AdminPaymentTable";
import { ErrorState, LoadingState } from "../../components/QueryState";
import { useDashboard } from "../../hooks/useAdmin";
import { formatDate } from "../../utils/course";

// A-01 관리자 대시보드 (FR-ADM-04). 원본 시안: docs/design/stitch/a_01_admin/code.html
// 시안의 "합격" 열은 할 일이 보이도록 "심사 대기"와 "결제 대기"로 나눴다.

const th = "px-lg py-sm font-caption text-caption text-ink-muted";
const td = "px-lg py-md font-body text-body-sm text-ink tabular-nums";

export default function AdminDashboardPage() {
  const query = useDashboard();

  return (
    <main className="flex-1 p-md md:p-xl flex flex-col gap-xl min-w-0">
      <h1 className="font-display text-display-md-mobile md:text-display-md text-ink">대시보드</h1>
      {query.isPending && <LoadingState label="대시보드를 불러오는 중이에요." />}
      {query.isError && <ErrorState error={query.error} onRetry={() => query.refetch()} />}
      {query.data && <DashboardContent data={query.data} />}
    </main>
  );
}

function DashboardContent({ data }: { data: Dashboard }) {
  const cards = [
    { label: "모집 중 기수", value: data.recruitingCohortCount, to: "/admin/cohorts" },
    { label: "심사 대기", value: data.pendingReviewCount, to: "/admin/applications" },
    { label: "결제 대기", value: data.pendingPaymentCount, to: "/admin/applications" },
    { label: "이번 주 환불 요청", value: data.weeklyRefundCount, to: "/admin/payments" },
  ];

  return (
    <>
      {/* 1. 요약 카드 4개 */}
      <section className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-md">
        {cards.map((card) => (
          <Link
            key={card.label}
            to={card.to}
            className="bg-surface-1 border border-hairline rounded-lg p-lg flex flex-col gap-xs hover:border-ink transition-colors duration-state-change"
          >
            <span className="font-caption text-caption text-ink-muted">{card.label}</span>
            <span className="font-display text-display-md text-ink tabular-nums">{card.value}</span>
          </Link>
        ))}
      </section>

      {/* 2. 모집 중 기수 */}
      <Section title="모집 중 기수">
        {data.recruitingCohorts.length === 0 ? (
          <Empty message="모집 중인 기수가 없어요." />
        ) : (
          <div className="bg-surface-1 border border-hairline rounded-xl overflow-x-auto">
            <table className="w-full text-left border-collapse whitespace-nowrap">
              <thead>
                <tr className="border-b border-hairline bg-canvas">
                  <th className={th}>과정·기수</th>
                  <th className={th}>모집 마감</th>
                  <th className={th}>지원</th>
                  <th className={th}>심사 대기</th>
                  <th className={th}>결제 대기</th>
                  <th className={th}>확정 / 정원</th>
                  <th className={`${th} text-right`}>관리</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-hairline-soft">
                {data.recruitingCohorts.map((c) => (
                  <tr key={c.cohortId}>
                    <td className="px-lg py-md font-body text-body-sm text-ink">
                      {c.courseTitle} {c.generation}기
                    </td>
                    <td className={`${td} text-ink-muted`}>{formatDate(c.recruitEndAt)}</td>
                    <td className={td}>{c.applicationCount}</td>
                    <td className={td}>{c.pendingReviewCount}</td>
                    <td className={td}>{c.pendingPaymentCount}</td>
                    <td className={td}>
                      {c.confirmedCount} / {c.capacity}
                    </td>
                    <td className="px-lg py-md text-right">
                      <Link
                        to={`/admin/cohorts/${c.cohortId}/applications`}
                        className="inline-flex items-center justify-center bg-primary text-on-primary font-caption text-caption px-sm py-xs rounded-md hover:opacity-90"
                      >
                        심사하기
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Section>

      {/* 3. 최근 결제 */}
      <Section
        title="최근 결제"
        action={
          <Link to="/admin/payments" className="font-body text-body-sm text-ink-muted hover:text-ink">
            전체 보기
          </Link>
        }
      >
        <AdminPaymentTable payments={data.recentPayments} emptyMessage="아직 결제가 없어요." />
      </Section>
    </>
  );
}

function Section({ title, action, children }: { title: string; action?: ReactNode; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-md">
      <div className="flex items-center justify-between">
        <h2 className="font-headline text-headline text-ink">{title}</h2>
        {action}
      </div>
      {children}
    </section>
  );
}

function Empty({ message }: { message: string }) {
  return (
    <div className="bg-surface-1 border border-hairline rounded-xl p-xl">
      <p className="font-body text-body-sm text-ink-muted">{message}</p>
    </div>
  );
}
