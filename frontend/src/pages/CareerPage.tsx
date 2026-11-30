import { Link } from "react-router";
import PageHero, { HeroStats, heroPrimaryButton, heroSecondaryButton } from "../components/PageHero";

// U-11 취업지원 (정적 안내 페이지, 내용은 예시 값)

const PILLARS = [
  {
    no: "01",
    icon: "record_voice_over",
    title: "현직자 1:1 코칭",
    lead: "지원 직무의 현직자가 합격할 때까지 곁에서 코칭합니다.",
    points: ["직무별 현직자 코치 매칭", "월 2회 정기 코칭 + 면접 직전 긴급 코칭", "커리어 방향·연봉 협상까지 상담"],
  },
  {
    no: "02",
    icon: "description",
    title: "이력서·자소서 분석",
    lead: "합격 서류 데이터와 코치의 눈으로 서류를 항목별로 진단합니다.",
    points: ["직무 적합도·성과 구체성 리포트", "코치의 문장 단위 첨삭", "기업별 맞춤 자기소개서 피드백"],
  },
  {
    no: "03",
    icon: "handshake",
    title: "인턴십·채용 연계",
    lead: "협약 기업에 커리어핏 수료생을 직접 추천합니다.",
    points: ["채용 협약 기업 우선 추천", "8주 인턴십 → 정규직 전환 트랙", "수료생 전용 비공개 채용 공고"],
  },
  {
    no: "04",
    icon: "groups",
    title: "오프라인 취업 프로그램",
    lead: "온라인 수업 밖에서도 만나고, 연습하고, 연결됩니다.",
    points: ["월 2회 커리어핏 라운지 정기 프로그램", "모의 면접 데이·포트폴리오 클리닉", "현직자 네트워킹 나잇"],
  },
];

const REPORT = [
  { label: "직무 적합도", score: 86 },
  { label: "성과의 구체성", score: 62 },
  { label: "문장 가독성", score: 91 },
  { label: "기술 스택 근거", score: 74 },
];

const PARTNERS = [
  "모아페이", "그린커머스", "오픈랩스", "데일리뱅크", "스텝헬스", "브릿지소프트",
  "루프게임즈", "하이브로직", "노바모빌리티", "클라우드나인", "픽셀스튜디오", "로컬마켓",
];

const PROGRAMS = [
  { date: "12.06", day: "토", title: "포트폴리오 클리닉", desc: "팀 프로젝트 결과물을 채용 담당자의 시선으로 점검", seats: "잔여 6석" },
  { date: "12.13", day: "토", title: "모의 면접 데이", desc: "현직자 면접관과 실전 기술·인성 면접 1:1 진행", seats: "잔여 3석" },
  { date: "12.18", day: "목", title: "현직자 네트워킹 나잇", desc: "백엔드·프론트엔드·디자인·PM 현직자와 테이블 토크", seats: "잔여 12석" },
  { date: "12.27", day: "토", title: "리크루팅 데이", desc: "협약 기업 채용 설명회와 현장 커피챗", seats: "사전 신청" },
];

const TIMELINE = [
  { phase: "수강 중", period: "1~6개월", items: ["커리어 진단 & 목표 직무 설정", "매주 코드·산출물 리뷰", "포트폴리오가 되는 팀 프로젝트"] },
  { phase: "수료 직후", period: "수료 ~ 1개월", items: ["이력서·자소서 분석 리포트", "현직자 1:1 코칭 시작", "협약 기업 추천 & 인턴십 연계"] },
  { phase: "수료 후", period: "최대 6개월", items: ["서류·면접 무제한 피드백", "오프라인 프로그램 상시 참여", "합격 후 연봉 협상 상담"] },
];

const STORIES = [
  { name: "김민준", track: "백엔드 10기", company: "핀테크 스타트업 서버 개발자", weeks: "수료 7주 만에 합격", quote: "모의 면접에서 받은 피드백이 실제 면접 질문과 거의 같았어요." },
  { name: "이지연", track: "UI/UX 디자인 5기", company: "커머스 플랫폼 프로덕트 디자이너", weeks: "인턴십 → 정규직 전환", quote: "인턴십 8주 동안 만든 결과물이 그대로 전환 평가가 됐습니다." },
  { name: "최도현", track: "PM 4기", company: "헬스케어 서비스 PM", weeks: "수료 11주 만에 합격", quote: "자소서 분석 리포트로 '성과의 구체성'을 고친 게 결정적이었어요." },
];

function SectionTitle({ eyebrow, title, description }: { eyebrow: string; title: string; description?: string }) {
  return (
    <div className="flex flex-col gap-xs max-w-2xl">
      <span className="font-eyebrow text-eyebrow text-ink-muted">{eyebrow}</span>
      <h2 className="font-display text-display-md-mobile md:text-display-md text-ink">{title}</h2>
      {description && <p className="font-body text-body text-ink-muted">{description}</p>}
    </div>
  );
}

export default function CareerPage() {
  return (
    <main className="flex-1">
      <PageHero
        eyebrow="Career Support"
        title={
          <>
            수료가 끝이 아니라,
            <br />
            <span className="text-accent">첫 출근</span>이 끝입니다.
          </>
        }
        description="커리어핏 취업지원팀은 수강 첫날부터 합격 후 연봉 협상까지 책임집니다. 현직자 코칭, 서류 분석, 채용 연계, 오프라인 프로그램까지 한 팀이 끝까지 함께해요."
        actions={
          <>
            <a href="#pillars" className={heroPrimaryButton}>
              <span>지원 프로그램 보기</span>
              <span className="material-symbols-outlined text-body-lg" aria-hidden="true">arrow_downward</span>
            </a>
            <Link to="/courses" className={heroSecondaryButton}>
              모집 중인 과정
            </Link>
          </>
        }
        aside={
          <div className="relative flex flex-col gap-sm" aria-hidden="true">
            {["서류 합격", "1차 면접 합격", "최종 합격"].map((step, i) => (
              <div
                key={step}
                className={`flex items-center justify-between rounded-lg border px-md py-sm ${
                  i === 2 ? "bg-accent border-accent text-on-primary" : "bg-inverse-ink/5 border-inverse-ink/15"
                }`}
                style={{ marginLeft: `${i * 32}px` }}
              >
                <span className="font-body text-body">{step}</span>
                <span className="material-symbols-outlined">{i === 2 ? "celebration" : "check_circle"}</span>
              </div>
            ))}
            <span className="font-caption text-caption text-inverse-ink-muted pt-xs" style={{ marginLeft: "64px" }}>
              백엔드 10기 김○○ 님 · 수료 7주 차
            </span>
          </div>
        }
        footer={
          <HeroStats
            stats={[
              { value: "120+", label: "채용 협약 기업" },
              { value: "80명", label: "현직자 코치" },
              { value: "6개월", label: "수료 후 1:1 관리" },
              { value: "월 2회", label: "오프라인 취업 프로그램" },
            ]}
          />
        }
      />

      {/* 1. 취업지원팀이 책임지는 4가지 */}
      <section id="pillars" className="max-w-[1280px] mx-auto px-lg py-section flex flex-col gap-xl scroll-mt-28">
        <SectionTitle
          eyebrow="취업지원팀이 책임지는 4가지"
          title="혼자 하는 취업 준비는 끝."
          description="열정 가득한 취업지원팀이 네 가지 프로그램으로 합격까지 이어지는 길을 함께 만듭니다."
        />
        <div className="grid grid-cols-1 md:grid-cols-2 gap-lg">
          {PILLARS.map((p) => (
            <article
              key={p.no}
              className="group bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-lg hover:border-ink transition-colors duration-state-change"
            >
              <div className="flex items-center justify-between">
                <span className="inline-flex items-center justify-center w-12 h-12 rounded-lg bg-surface-2 text-ink group-hover:bg-accent group-hover:text-on-primary transition-colors duration-state-change">
                  <span className="material-symbols-outlined" aria-hidden="true">{p.icon}</span>
                </span>
                <span className="font-mono text-mono text-ink-muted">{p.no}</span>
              </div>
              <div className="flex flex-col gap-xs">
                <h3 className="font-card text-card-title text-ink">{p.title}</h3>
                <p className="font-body text-body text-ink-muted">{p.lead}</p>
              </div>
              <ul className="flex flex-col gap-xs pt-md border-t border-hairline-soft">
                {p.points.map((point) => (
                  <li key={point} className="flex items-start gap-xs font-body text-body-sm text-ink">
                    <span className="material-symbols-outlined text-accent text-body-lg" aria-hidden="true">check</span>
                    {point}
                  </li>
                ))}
              </ul>
            </article>
          ))}
        </div>
      </section>

      {/* 2. 이력서 분석 리포트 미리보기 */}
      <section className="bg-surface-2">
        <div className="max-w-[1280px] mx-auto px-lg py-section grid grid-cols-1 lg:grid-cols-2 gap-xxl items-center">
          <SectionTitle
            eyebrow="이력서·자소서 분석"
            title="감이 아니라, 리포트로 고칩니다."
            description="합격 서류에서 뽑은 기준으로 내 서류를 항목별로 점수화하고, 가장 낮은 항목부터 코치와 함께 다시 씁니다."
          />
          <div className="bg-surface-1 border border-hairline rounded-xl p-lg md:p-xl flex flex-col gap-lg">
            <div className="flex items-center justify-between">
              <div className="flex flex-col">
                <span className="font-caption text-caption text-ink-muted">서류 분석 리포트 · 백엔드 직무</span>
                <span className="font-card text-card-title text-ink">종합 78점</span>
              </div>
              <span className="font-caption text-caption bg-canvas border border-hairline px-sm py-xxs rounded-pill">
                지난주 대비 +12
              </span>
            </div>
            <ul className="flex flex-col gap-md">
              {REPORT.map((r) => (
                <li key={r.label} className="flex flex-col gap-xxs">
                  <div className="flex items-center justify-between font-body text-body-sm">
                    <span className="text-ink">{r.label}</span>
                    <span className="text-ink-muted tabular-nums">{r.score}</span>
                  </div>
                  <div className="h-2 rounded-pill bg-surface-2 overflow-hidden">
                    <div
                      className={`h-full rounded-pill ${r.score < 70 ? "bg-accent" : "bg-ink"}`}
                      style={{ width: `${r.score}%` }}
                    />
                  </div>
                </li>
              ))}
            </ul>
            <div className="bg-canvas rounded-lg p-md flex items-start gap-sm">
              <span className="material-symbols-outlined text-accent" aria-hidden="true">tips_and_updates</span>
              <p className="font-body text-body-sm text-ink">
                “트래픽을 개선했다” 대신 <strong className="font-semibold">“캐시 도입으로 응답 시간을 820ms → 140ms로 줄였다”</strong>처럼
                숫자로 바꿔 보세요.
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* 3. 채용 협약 기업 */}
      <section className="max-w-[1280px] mx-auto px-lg py-section flex flex-col gap-xl">
        <SectionTitle
          eyebrow="인턴십·채용 연계"
          title="120개 협약 기업이 기다립니다."
          description="커리어핏 수료생에게만 열리는 추천 채용과 8주 인턴십으로 첫 경력을 시작하세요."
        />
        <ul className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-sm">
          {PARTNERS.map((name) => (
            <li
              key={name}
              className="h-20 bg-surface-1 border border-hairline rounded-lg flex items-center justify-center font-display text-body-lg font-semibold text-ink-muted hover:text-ink transition-colors duration-state-change"
            >
              {name}
            </li>
          ))}
        </ul>
        <ol className="grid grid-cols-1 md:grid-cols-4 gap-sm">
          {["수료", "협약 기업 추천", "8주 인턴십", "정규직 전환"].map((step, i) => (
            <li key={step} className="flex items-center gap-sm bg-surface-1 border border-hairline rounded-lg px-md py-sm">
              <span
                className={`inline-flex items-center justify-center w-8 h-8 rounded-full font-mono text-mono ${
                  i === 3 ? "bg-accent text-on-primary" : "bg-surface-2 text-ink"
                }`}
              >
                {i + 1}
              </span>
              <span className="font-body text-body text-ink">{step}</span>
            </li>
          ))}
        </ol>
        <p className="font-caption text-caption text-ink-muted">* 기업명은 예시이며, 협약 기업과 채용 일정은 기수별로 달라질 수 있습니다.</p>
      </section>

      {/* 4. 오프라인 취업 프로그램 */}
      <section className="bg-inverse-canvas text-inverse-ink">
        <div className="max-w-[1280px] mx-auto px-lg py-section grid grid-cols-1 lg:grid-cols-12 gap-xxl">
          <div className="lg:col-span-4 flex flex-col gap-md">
            <span className="font-eyebrow text-eyebrow text-inverse-ink-muted">오프라인 취업 프로그램</span>
            <h2 className="font-display text-display-md-mobile md:text-display-md text-inverse-ink">
              12월, 커리어핏 라운지에서 만나요.
            </h2>
            <p className="font-body text-body text-inverse-ink-muted">
              수업은 온라인으로, 취업 준비는 함께. 수강생·수료생이라면 누구나 신청할 수 있습니다.
            </p>
            <span className="inline-flex items-center gap-xs font-caption text-caption text-inverse-ink-muted">
              <span className="material-symbols-outlined text-body-sm" aria-hidden="true">location_on</span>
              서울 강남 · 커리어핏 라운지
            </span>
          </div>
          <ul className="lg:col-span-8 flex flex-col divide-y divide-inverse-ink/15 border-y border-inverse-ink/15">
            {PROGRAMS.map((p) => (
              <li key={p.title} className="flex items-center gap-lg py-md">
                <div className="flex flex-col items-center w-14 shrink-0">
                  <span className="font-display text-card-title text-inverse-ink tabular-nums">{p.date}</span>
                  <span className="font-caption text-caption text-inverse-ink-muted">{p.day}요일</span>
                </div>
                <div className="flex-1 flex flex-col gap-xxs">
                  <span className="font-body text-body text-inverse-ink">{p.title}</span>
                  <span className="font-body text-body-sm text-inverse-ink-muted">{p.desc}</span>
                </div>
                <span className="hidden sm:inline font-caption text-caption text-accent whitespace-nowrap">{p.seats}</span>
              </li>
            ))}
          </ul>
        </div>
      </section>

      {/* 5. 단계별 지원 */}
      <section className="max-w-[1280px] mx-auto px-lg py-section flex flex-col gap-xl">
        <SectionTitle eyebrow="단계별 지원" title="첫날부터 합격 후까지, 끊김 없이." />
        <ol className="grid grid-cols-1 md:grid-cols-3 gap-lg">
          {TIMELINE.map((t, i) => (
            <li key={t.phase} className="relative bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-md">
              <div className="flex items-center justify-between">
                <span className="font-mono text-mono text-accent">STEP {i + 1}</span>
                <span className="font-caption text-caption text-ink-muted">{t.period}</span>
              </div>
              <h3 className="font-card text-card-title text-ink">{t.phase}</h3>
              <ul className="flex flex-col gap-xs">
                {t.items.map((item) => (
                  <li key={item} className="flex items-start gap-xs font-body text-body-sm text-ink-muted">
                    <span className="w-1.5 h-1.5 mt-2 rounded-full bg-ink shrink-0" aria-hidden="true" />
                    {item}
                  </li>
                ))}
              </ul>
            </li>
          ))}
        </ol>
      </section>

      {/* 6. 합류 사례 */}
      <section className="max-w-[1280px] mx-auto px-lg pb-section flex flex-col gap-xl">
        <SectionTitle eyebrow="합류 사례" title="먼저 출근한 수료생들" />
        <div className="grid grid-cols-1 md:grid-cols-3 gap-lg">
          {STORIES.map((s) => (
            <article key={s.name} className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-lg justify-between">
              <span className="self-start font-caption text-caption bg-accent text-on-primary px-sm py-xxs rounded-pill">{s.weeks}</span>
              <p className="font-body text-body-lg text-ink">“{s.quote}”</p>
              <div className="flex flex-col pt-md border-t border-hairline-soft">
                <span className="font-body text-body-sm text-ink">{s.name} · {s.track}</span>
                <span className="font-caption text-caption text-ink-muted">{s.company}</span>
              </div>
            </article>
          ))}
        </div>
        <Link to="/library" className="self-start inline-flex items-center gap-xs font-button text-button text-ink underline underline-offset-4">
          도서관에서 더 많은 후기 보기
          <span className="material-symbols-outlined text-body-lg" aria-hidden="true">arrow_forward</span>
        </Link>
      </section>

      {/* 7. 지원 안내 띠 */}
      <section className="max-w-[1280px] mx-auto px-lg pb-section">
        <div className="relative overflow-hidden bg-accent text-on-primary rounded-xxl px-lg py-xxl md:px-xxl flex flex-col md:flex-row md:items-center justify-between gap-lg">
          <div className="flex flex-col gap-xs">
            <h2 className="font-display text-display-md-mobile md:text-display-md">취업지원은 모든 수강생에게 기본입니다.</h2>
            <p className="font-body text-body-lg text-on-primary/80">추가 비용 없이, 수강을 확정하는 순간부터 시작됩니다.</p>
          </div>
          <Link
            to="/courses"
            className="shrink-0 inline-flex items-center justify-center gap-xs bg-primary text-on-primary font-button text-button px-lg py-sm min-h-12 rounded-md hover:opacity-90"
          >
            과정 둘러보기
            <span className="material-symbols-outlined text-body-lg" aria-hidden="true">arrow_forward</span>
          </Link>
        </div>
      </section>
    </main>
  );
}
