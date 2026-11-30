import { useState } from "react";
import { Link } from "react-router";
import FaqList, { type Faq } from "../components/FaqList";
import PageHero, { heroPrimaryButton, heroSecondaryButton } from "../components/PageHero";

// U-13 내일배움카드: 국비지원 안내 (정적 안내 페이지)
// 정부 제도 기준은 바뀔 수 있어 모든 수치에 "고용24에서 최종 확인" 안내를 붙인다.
// 발급 대상·제외 대상·훈련장려금 조건은 2026-11 기준 공개 안내 자료를 참고해 요약했다(공식 기준은 고용24).

const WORK24_URL = "https://www.work24.go.kr";

const SUB_NAV = [
  { href: "#apply", label: "신청 방법" },
  { href: "#eligibility", label: "발급 대상" },
  { href: "#incentive", label: "훈련장려금" },
  { href: "#card-faq", label: "자주 묻는 질문" },
];

const STEPS = [
  { icon: "person_add", title: "고용24 회원가입", desc: "고용24에서 개인회원으로 가입하고 본인 인증을 합니다." },
  { icon: "edit_document", title: "카드 발급 신청", desc: "신청 자격을 확인하고 발급 신청서 작성과 동의를 마칩니다." },
  { icon: "approval", title: "고용센터 심사·승인", desc: "관할 고용센터가 자격을 확인합니다. 시기에 따라 기간이 달라요." },
  { icon: "credit_card", title: "카드 수령 & 지원", desc: "카드사를 골라 카드를 받고, 커리어핏 국비지원 기수에 지원합니다." },
];

const ELIGIBLE = [
  "취업을 준비하는 구직자(실업자)",
  "더 나은 일자리로 이직을 희망하는 분",
  "역량 향상을 원하는 재직자",
  "졸업까지 2년 이내 남은 대학(원)생",
  "새 출발을 준비하는 중장년",
];

const EXCLUDED = [
  "공무원, 사립학교 교직원",
  "만 75세 이상",
  "졸업까지 2년 넘게 남은 대학(원)생, 고등학생",
  "45세 미만이면서 월 임금 300만 원 이상인 대규모기업 근로자",
  "연 매출 4억 원 이상 자영업자",
  "월평균 소득 500만 원 이상 특수형태근로종사자",
];

const CHECKS = [
  "공무원 또는 사립학교 교직원인가요?",
  "졸업까지 2년 넘게 남은 대학(원)생이거나 고등학생인가요?",
  "45세 미만이고, 월 임금 300만 원 이상인 대규모기업에 다니고 있나요?",
];

const INCENTIVE_TARGETS = [
  "140시간 이상 과정을 듣는 실업자",
  "주 15시간 미만으로 일하는 고용보험 피보험자",
  "140시간 이상 과정을 듣는 자영업자 피보험자",
  "기타 고용노동부가 정한 대상",
];

const CARD_FAQS: Faq[] = [
  {
    q: "카드 발급까지 얼마나 걸리나요?",
    a: "신청 후 고용센터 심사·승인과 카드 수령까지 시기와 지역에 따라 기간이 다릅니다. 개강일에 맞추려면 지원과 동시에, 최소 2~3주 여유를 두고 신청하는 것을 권장합니다.",
  },
  {
    q: "국비지원 기수와 자비 기수는 무엇이 다른가요?",
    a: "커리어핏은 기수마다 국비지원 또는 자비로 운영됩니다. 국비지원 기수는 내일배움카드로 교육비를 지원받고 훈련장려금도 받을 수 있으며, 자비 기수는 카드 없이 수강료를 결제해 수강합니다. 기수별 구분은 과정 페이지에서 확인할 수 있어요.",
  },
  {
    q: "출석률 80%를 못 채우면 어떻게 되나요?",
    a: "해당 단위기간(1개월)의 훈련장려금은 지급되지 않습니다. 다음 단위기간에 다시 80% 이상을 채우면 그달부터 다시 지급 대상이 됩니다. 수료 기준 출석률은 별도로 관리되니 운영 매니저 안내를 꼭 확인해 주세요.",
  },
  {
    q: "이미 카드가 있는데 다시 신청해야 하나요?",
    a: "유효기간이 남아 있고 잔액·참여 조건을 충족하면 기존 카드로 지원할 수 있습니다. 카드 상태와 남은 지원 한도는 고용24 마이페이지에서 확인해 주세요.",
  },
  {
    q: "제도와 관련해 더 자세히 물어볼 곳이 있나요?",
    a: "카드 발급·훈련장려금 등 제도 자체는 고용노동부 고객상담센터(국번 없이 1350)나 관할 고용센터에서, 커리어핏 국비지원 기수 관련 내용은 커리어핏 고객센터(010-8432-2077)에서 안내해 드립니다.",
  },
];

function SectionTitle({ eyebrow, title, description }: { eyebrow: string; title: string; description?: string }) {
  return (
    <div className="flex flex-col gap-xs max-w-2xl">
      <span className="font-eyebrow text-eyebrow text-accent">{eyebrow}</span>
      <h2 className="font-display text-display-md-mobile md:text-display-md text-ink">{title}</h2>
      {description && <p className="font-body text-body text-ink-muted">{description}</p>}
    </div>
  );
}

function CardVisual() {
  return (
    <div className="relative h-[300px]" aria-hidden="true">
      <div className="absolute right-6 top-2 w-[340px] aspect-[1.586] rounded-xl bg-inverse-ink/10 border border-inverse-ink/15 rotate-[8deg]" />
      <div className="absolute right-12 top-10 w-[340px] aspect-[1.586] rounded-xl bg-accent overflow-hidden -rotate-[6deg] shadow-2xl p-lg flex flex-col justify-between">
        <svg className="absolute inset-0 w-full h-full">
          <defs>
            <pattern id="card-lines" width="18" height="18" patternUnits="userSpaceOnUse" patternTransform="rotate(35)">
              <line x1="0" y1="0" x2="0" y2="18" className="stroke-on-primary/15" strokeWidth="6" />
            </pattern>
          </defs>
          <rect width="100%" height="100%" fill="url(#card-lines)" />
        </svg>
        <div className="relative flex items-center justify-between text-on-primary">
          <span className="font-body text-body-sm font-semibold">국민내일배움카드</span>
          <span className="material-symbols-outlined">contactless</span>
        </div>
        <div className="relative w-11 h-8 rounded-sm bg-on-primary/70" />
        <div className="relative flex items-end justify-between text-on-primary">
          <span className="font-mono text-mono tracking-widest">**** **** **** 2027</span>
          <span className="font-caption text-caption">CAREERFIT</span>
        </div>
      </div>
    </div>
  );
}

export default function NaeilCardPage() {
  const [answers, setAnswers] = useState<(boolean | null)[]>(CHECKS.map(() => null));
  const [attendance, setAttendance] = useState(85);

  const answeredAll = answers.every((a) => a !== null);
  const blocked = answers.some((a) => a === true);
  const paid = attendance >= 80;

  return (
    <main className="flex-1">
      <PageHero
        eyebrow="Naeil Learning Card"
        title={
          <>
            교육비 걱정은
            <br />
            <span className="text-accent">내일배움카드</span>로.
          </>
        }
        description="커리어핏 국비지원 기수는 국민내일배움카드로 교육비를 지원받고, 꾸준히 출석하면 매달 훈련장려금도 받을 수 있어요. 신청부터 수령까지 한 페이지로 정리했습니다."
        actions={
          <>
            <a href={WORK24_URL} target="_blank" rel="noreferrer" className={heroPrimaryButton}>
              <span>고용24에서 신청하기</span>
              <span className="material-symbols-outlined text-body-lg" aria-hidden="true">open_in_new</span>
            </a>
            <a href="#eligibility" className={heroSecondaryButton}>
              발급 대상 확인
            </a>
          </>
        }
        aside={<CardVisual />}
      />

      {/* 페이지 안 이동 메뉴 */}
      <nav aria-label="내일배움카드 안내 목차" className="sticky top-[100px] z-20 bg-canvas/90 backdrop-blur border-b border-hairline-soft">
        <div className="max-w-[1280px] mx-auto px-lg flex gap-xs overflow-x-auto py-sm">
          {SUB_NAV.map((item) => (
            <a
              key={item.href}
              href={item.href}
              className="whitespace-nowrap font-body text-body-sm text-ink-muted hover:text-ink hover:bg-surface-2 px-sm py-xs rounded-md"
            >
              {item.label}
            </a>
          ))}
        </div>
      </nav>

      {/* 혜택 요약 */}
      <section className="max-w-[1280px] mx-auto px-lg pt-section">
        <div className="grid grid-cols-1 md:grid-cols-3 gap-lg">
          {[
            { icon: "savings", title: "교육비 지원", desc: "국비지원 기수의 교육비를 카드로 지원받아요. 자부담금이 있으면 과정 페이지에 함께 안내합니다." },
            { icon: "payments", title: "매달 훈련장려금", desc: "단위기간(1개월) 출석률 80% 이상이면 등록한 계좌로 훈련장려금이 지급돼요." },
            { icon: "work", title: "취업지원까지 그대로", desc: "국비지원 기수도 현직자 코칭, 서류 분석, 채용 연계를 똑같이 받습니다." },
          ].map((b) => (
            <article key={b.title} className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-md">
              <span className="inline-flex items-center justify-center w-12 h-12 rounded-lg bg-accent text-on-primary">
                <span className="material-symbols-outlined" aria-hidden="true">{b.icon}</span>
              </span>
              <h3 className="font-card text-card-title text-ink">{b.title}</h3>
              <p className="font-body text-body-sm text-ink-muted">{b.desc}</p>
            </article>
          ))}
        </div>
      </section>

      {/* 1. 신청 방법 */}
      <section id="apply" className="max-w-[1280px] mx-auto px-lg py-section flex flex-col gap-xl scroll-mt-40">
        <SectionTitle eyebrow="신청 방법" title="4단계면 충분해요." description="카드 발급에는 시간이 걸릴 수 있으니 커리어핏 지원과 동시에 미리 신청하세요." />
        <ol className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-lg">
          {STEPS.map((s, i) => (
            <li key={s.title} className="relative bg-surface-1 border border-hairline rounded-xl p-lg flex flex-col gap-md">
              <div className="flex items-center justify-between">
                <span className="material-symbols-outlined text-ink" aria-hidden="true">{s.icon}</span>
                <span className="font-display text-display-md text-surface-2 leading-none">{i + 1}</span>
              </div>
              <h3 className="font-body text-body-lg font-medium text-ink">{s.title}</h3>
              <p className="font-body text-body-sm text-ink-muted">{s.desc}</p>
            </li>
          ))}
        </ol>
        <div className="bg-surface-2 rounded-lg p-md flex items-start gap-sm">
          <span className="material-symbols-outlined text-accent" aria-hidden="true">lightbulb</span>
          <p className="font-body text-body-sm text-ink">
            <strong className="font-semibold">발급 꿀팁</strong> · 개강일부터 거꾸로 계산해 여유 있게 신청하세요. 카드사는 평소 쓰는 곳으로 고르면 수령과 관리가 편합니다.
          </p>
        </div>
      </section>

      {/* 2. 발급 대상 */}
      <section id="eligibility" className="bg-surface-2 scroll-mt-40">
        <div className="max-w-[1280px] mx-auto px-lg py-section flex flex-col gap-xl">
          <SectionTitle eyebrow="발급 대상" title="나도 받을 수 있을까?" description="국민 누구나 신청할 수 있지만, 일부는 발급 대상에서 제외됩니다." />
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-lg">
            <div className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-md">
              <h3 className="inline-flex items-center gap-xs font-card text-card-title text-ink">
                <span className="material-symbols-outlined text-semantic-success" aria-hidden="true">check_circle</span>
                발급 대상
              </h3>
              <ul className="flex flex-col gap-sm">
                {ELIGIBLE.map((e) => (
                  <li key={e} className="font-body text-body-sm text-ink">· {e}</li>
                ))}
              </ul>
            </div>
            <div className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-md">
              <h3 className="inline-flex items-center gap-xs font-card text-card-title text-ink">
                <span className="material-symbols-outlined text-semantic-error" aria-hidden="true">cancel</span>
                발급 제외 대상
              </h3>
              <ul className="flex flex-col gap-sm">
                {EXCLUDED.map((e) => (
                  <li key={e} className="font-body text-body-sm text-ink">· {e}</li>
                ))}
              </ul>
            </div>

            {/* 3초 자가 진단 */}
            <div className="bg-inverse-canvas text-inverse-ink rounded-xl p-xl flex flex-col gap-md">
              <h3 className="font-card text-card-title">3초 자가 진단</h3>
              <ol className="flex flex-col gap-md">
                {CHECKS.map((c, i) => (
                  <li key={c} className="flex flex-col gap-xs">
                    <span className="font-body text-body-sm">{i + 1}. {c}</span>
                    <div className="flex gap-xs" role="radiogroup" aria-label={c}>
                      {[
                        { v: true, label: "예" },
                        { v: false, label: "아니요" },
                      ].map((opt) => (
                        <button
                          key={opt.label}
                          type="button"
                          role="radio"
                          aria-checked={answers[i] === opt.v}
                          onClick={() => setAnswers((prev) => prev.map((a, j) => (j === i ? opt.v : a)))}
                          className={`flex-1 font-button text-button min-h-10 rounded-md border transition-colors duration-state-change ${
                            answers[i] === opt.v
                              ? "bg-accent border-accent text-on-primary"
                              : "border-inverse-ink/25 text-inverse-ink hover:bg-inverse-ink/10"
                          }`}
                        >
                          {opt.label}
                        </button>
                      ))}
                    </div>
                  </li>
                ))}
              </ol>
              <div role="status" className="mt-auto pt-md border-t border-inverse-ink/15 min-h-16">
                {!answeredAll ? (
                  <p className="font-body text-body-sm text-inverse-ink-muted">세 질문에 모두 답하면 결과가 나와요.</p>
                ) : blocked ? (
                  <p className="font-body text-body-sm">
                    <strong className="font-semibold text-accent">발급이 어려울 수 있어요.</strong> 자비 기수로 지원하거나, 고객센터에서 상담받아 보세요.
                  </p>
                ) : (
                  <p className="font-body text-body-sm">
                    <strong className="font-semibold text-accent">발급 대상일 가능성이 높아요!</strong> 고용24에서 바로 신청해 보세요.
                  </p>
                )}
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* 3. 훈련장려금 */}
      <section id="incentive" className="max-w-[1280px] mx-auto px-lg py-section grid grid-cols-1 lg:grid-cols-2 gap-xxl items-start scroll-mt-40">
        <div className="flex flex-col gap-lg">
          <SectionTitle eyebrow="훈련장려금" title="출석만 잘해도, 매달 받아요." />
          <div className="flex items-end gap-xs">
            <span className="font-body text-body text-ink-muted pb-xs">매월 최대</span>
            <span className="font-display text-display-xl-mobile md:text-display-xl text-accent tabular-nums">36만 원</span>
            <span className="font-body text-body text-ink-muted pb-xs">*</span>
          </div>
          <div className="flex flex-col gap-sm">
            <h3 className="font-body text-body font-medium text-ink">지급 대상</h3>
            <ul className="flex flex-col gap-xs">
              {INCENTIVE_TARGETS.map((t) => (
                <li key={t} className="flex items-start gap-xs font-body text-body-sm text-ink-muted">
                  <span className="material-symbols-outlined text-accent text-body-lg" aria-hidden="true">check</span>
                  {t}
                </li>
              ))}
            </ul>
          </div>
          <p className="font-caption text-caption text-ink-muted">
            * 지급 금액과 대상은 고용노동부 기준에 따라 달라지며 수시로 바뀔 수 있습니다. 정확한 금액은 고용24 공지를 확인해 주세요.
          </p>
        </div>

        {/* 출석률 시뮬레이터 */}
        <div className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-lg">
          <div className="flex items-center justify-between">
            <h3 className="font-card text-card-title text-ink">이번 달 출석률</h3>
            <span className="font-display text-display-md text-ink tabular-nums">{attendance}%</span>
          </div>
          <div className="relative">
            <input
              type="range"
              min={50}
              max={100}
              value={attendance}
              onChange={(e) => setAttendance(Number(e.target.value))}
              aria-label="이번 달 출석률"
              className="w-full accent-accent"
            />
            <div className="flex justify-between font-caption text-caption text-ink-muted pt-xxs">
              <span>50%</span>
              <span className="text-ink">기준 80%</span>
              <span>100%</span>
            </div>
          </div>
          <div className="grid grid-cols-[repeat(20,minmax(0,1fr))] gap-[3px]" aria-hidden="true">
            {Array.from({ length: 20 }, (_, i) => {
              const attended = i < Math.round((attendance / 100) * 20);
              return <span key={i} className={`h-6 rounded-xs ${attended ? (paid ? "bg-accent" : "bg-ink-muted") : "bg-surface-2"}`} />;
            })}
          </div>
          <p className="font-caption text-caption text-ink-muted -mt-sm">훈련일 20일 기준, 칸 하나가 하루예요.</p>
          <div
            role="status"
            className={`rounded-lg p-md flex items-center gap-sm ${paid ? "bg-accent text-on-primary" : "bg-surface-2 text-ink"}`}
          >
            <span className="material-symbols-outlined" aria-hidden="true">{paid ? "celebration" : "sentiment_dissatisfied"}</span>
            <span className="font-body text-body-sm">
              {paid
                ? "이번 달 훈련장려금 지급 대상이에요!"
                : `${Math.ceil(0.8 * 20) - Math.round((attendance / 100) * 20)}일만 더 출석하면 지급 대상이 돼요.`}
            </span>
          </div>
        </div>
      </section>

      {/* 4. FAQ */}
      <section id="card-faq" className="max-w-[1280px] mx-auto px-lg pb-section grid grid-cols-1 lg:grid-cols-12 gap-xl scroll-mt-40">
        <div className="lg:col-span-4">
          <SectionTitle eyebrow="자주 묻는 질문" title="국비지원, 이것만 알면 돼요." />
        </div>
        <div className="lg:col-span-8">
          <FaqList items={CARD_FAQS} />
        </div>
      </section>

      {/* 안내 띠 */}
      <section className="max-w-[1280px] mx-auto px-lg pb-section">
        <div className="bg-inverse-canvas text-inverse-ink rounded-xxl px-lg py-xxl md:px-xxl flex flex-col md:flex-row md:items-center justify-between gap-lg">
          <div className="flex flex-col gap-xs">
            <h2 className="font-display text-display-md-mobile md:text-display-md">카드 준비가 끝났다면, 이제 지원할 차례.</h2>
            <p className="font-body text-body text-inverse-ink-muted">
              이 페이지는 이해를 돕기 위한 요약이에요. 제도 기준은 고용24 또는 고용노동부 고객상담센터(1350)에서 최종 확인해 주세요.
            </p>
          </div>
          <Link to="/courses" className={`${heroPrimaryButton} shrink-0`}>
            국비지원 과정 보기
            <span className="material-symbols-outlined text-body-lg" aria-hidden="true">arrow_forward</span>
          </Link>
        </div>
      </section>
    </main>
  );
}
