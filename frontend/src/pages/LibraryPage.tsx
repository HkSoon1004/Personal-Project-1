import { useState } from "react";
import { Link } from "react-router";
import PageHero from "../components/PageHero";

// U-12 도서관: 수강생 후기, IT 트렌드, 추천 공고 (정적 안내 페이지, 내용은 예시 값)

type Tab = "all" | "reviews" | "trends" | "jobs";

const TABS: { id: Tab; label: string; count: number }[] = [
  { id: "all", label: "전체", count: 18 },
  { id: "reviews", label: "수강생 후기", count: 6 },
  { id: "trends", label: "IT 트렌드", count: 6 },
  { id: "jobs", label: "추천 공고", count: 6 },
];

const REVIEWS = [
  { name: "정하은", track: "백엔드 11기", rating: 5, title: "비전공자가 6개월 만에 트래픽을 이야기하게 되기까지", body: "처음엔 트랜잭션이 뭔지도 몰랐는데, 매주 받은 PR 리뷰 덕분에 '왜 이렇게 짰는지' 설명할 수 있게 됐어요.", company: "물류 플랫폼 백엔드 개발자" },
  { name: "박서준", track: "프론트엔드 7기", rating: 5, title: "렌더링 최적화 과제 하나가 면접을 바꿨다", body: "Lighthouse 점수를 48에서 92로 올린 과제를 그대로 포트폴리오에 넣었고, 면접 내내 그 얘기만 했습니다.", company: "커머스 프론트엔드 개발자" },
  { name: "이지연", track: "UI/UX 디자인 5기", rating: 5, title: "디자이너가 개발자와 같은 언어로 말하는 법", body: "디자인 토큰을 직접 정의하고 개발자에게 넘겨 본 경험이 실무 첫 주부터 큰 도움이 됐어요.", company: "프로덕트 디자이너" },
  { name: "최도현", track: "PM 4기", rating: 4, title: "기획서보다 지표를 먼저 쓰게 된 이유", body: "북극성 지표부터 정하고 기능을 거꾸로 설계하는 훈련이 PM 면접에서 가장 많이 질문받은 부분이었습니다.", company: "헬스케어 서비스 PM" },
  { name: "오세린", track: "백엔드 10기", rating: 5, title: "동시성 테스트 통과하던 날의 기록", body: "정원 선점 로직을 동시 요청 100개로 테스트하면서 락과 원자적 UPDATE의 차이를 몸으로 배웠어요.", company: "핀테크 서버 개발자" },
  { name: "한도윤", track: "프론트엔드 6기", rating: 4, title: "직장 그만두고 부트캠프, 후회 없을까?", body: "6개월 풀타임이 쉽진 않았지만, 같은 목표를 가진 동기들과 매일 9시에 접속하던 루틴이 버티게 해 줬어요.", company: "에듀테크 프론트엔드 개발자" },
];

const TRENDS = [
  { tag: "채용", icon: "trending_up", date: "2026.11.27", read: "6분", title: "2026 하반기 신입 개발자 채용, ‘AI 활용 역량’이 기본값이 됐다", summary: "코딩 테스트 대신 AI 도구와 함께 문제를 푸는 과제형 전형이 늘고 있습니다." },
  { tag: "백엔드", icon: "dns", date: "2026.11.24", read: "8분", title: "가상 스레드 이후, 자바 서버는 어떻게 달라졌나", summary: "프레임워크 없이 JDK만으로 서버를 만드는 시도가 다시 주목받는 이유." },
  { tag: "프론트엔드", icon: "web", date: "2026.11.20", read: "7분", title: "React 19 이후 실무 프론트엔드에서 바뀐 다섯 가지", summary: "서버 컴포넌트와 액션이 폼과 데이터 패칭 코드를 어떻게 바꿨는지 정리했습니다." },
  { tag: "디자인", icon: "palette", date: "2026.11.17", read: "5분", title: "디자인 토큰, 어디까지 코드로 가져가야 할까", summary: "색·간격·타이포를 토큰으로 관리하는 팀이 핸드오프 시간을 줄이는 방법." },
  { tag: "PM", icon: "insights", date: "2026.11.12", read: "6분", title: "AI 에이전트 제품의 PM이 보는 새로운 지표들", summary: "작업 완료율, 사람 개입률 등 기존 퍼널로는 보이지 않는 지표를 소개합니다." },
  { tag: "커리어", icon: "work_history", date: "2026.11.06", read: "4분", title: "포트폴리오에서 채용 담당자가 30초 안에 보는 것", summary: "README 첫 화면, 문제 정의, 숫자로 된 결과 — 세 가지만 기억하세요." },
];

const JOBS = [
  { company: "모아페이", role: "백엔드 개발자 (신입)", track: "백엔드", location: "서울 성수", dday: 5, tags: ["Java", "Spring", "MySQL"], hot: true },
  { company: "그린커머스", role: "프론트엔드 개발자 (신입·주니어)", track: "프론트엔드", location: "서울 강남", dday: 9, tags: ["React", "TypeScript"], hot: true },
  { company: "픽셀스튜디오", role: "프로덕트 디자이너 (신입)", track: "디자인", location: "판교", dday: 12, tags: ["Figma", "디자인 시스템"], hot: false },
  { company: "스텝헬스", role: "서비스 기획자 / PM (주니어)", track: "PM", location: "서울 역삼", dday: 14, tags: ["데이터 분석", "SQL"], hot: false },
  { company: "데일리뱅크", role: "서버 개발 인턴 (정규직 전환형)", track: "백엔드", location: "서울 여의도", dday: 20, tags: ["Kotlin", "Redis"], hot: false },
  { company: "오픈랩스", role: "웹 프론트엔드 인턴", track: "프론트엔드", location: "원격 근무", dday: 27, tags: ["Next.js", "Tailwind"], hot: false },
];

function SectionHeader({ title, more, onMore }: { title: string; more?: string; onMore?: () => void }) {
  return (
    <div className="flex items-end justify-between gap-md">
      <h2 className="font-display text-display-md-mobile md:text-display-md text-ink">{title}</h2>
      {more && onMore && (
        <button
          type="button"
          onClick={onMore}
          className="inline-flex items-center gap-xxs font-button text-button text-ink whitespace-nowrap hover:underline underline-offset-4"
        >
          {more}
          <span className="material-symbols-outlined text-body-lg" aria-hidden="true">arrow_forward</span>
        </button>
      )}
    </div>
  );
}

function Stars({ rating }: { rating: number }) {
  return (
    <span className="inline-flex" aria-label={`별점 ${rating}점`}>
      {[1, 2, 3, 4, 5].map((n) => (
        <span
          key={n}
          className={`material-symbols-outlined text-body ${n <= rating ? "text-accent" : "text-hairline"}`}
          style={{ fontVariationSettings: "'FILL' 1" }}
          aria-hidden="true"
        >
          star
        </span>
      ))}
    </span>
  );
}

export default function LibraryPage() {
  const [tab, setTab] = useState<Tab>("all");
  const show = (t: Tab) => tab === "all" || tab === t;
  const limit = (n: number) => (tab === "all" ? n : undefined);

  return (
    <main className="flex-1">
      <PageHero
        eyebrow="CareerFit Library"
        title={
          <>
            읽다 보면 <span className="text-accent">커리어</span>가
            <br />
            보이는 도서관
          </>
        }
        description="먼저 걸어간 수강생들의 이야기, 지금 알아야 할 IT 트렌드, 커리어핏이 골라 둔 추천 공고까지 한곳에 모았습니다."
        aside={
          <div className="grid grid-cols-2 gap-sm" aria-hidden="true">
            {[
              { icon: "reviews", label: "수강생 후기", n: "6" },
              { icon: "newspaper", label: "IT 트렌드", n: "6" },
              { icon: "work", label: "추천 공고", n: "6" },
              { icon: "auto_stories", label: "이번 주 새 글", n: "3" },
            ].map((c, i) => (
              <div
                key={c.label}
                className={`rounded-xl p-lg flex flex-col gap-xl ${i === 0 ? "bg-accent text-on-primary" : "bg-inverse-ink/5 border border-inverse-ink/15"}`}
              >
                <span className="material-symbols-outlined">{c.icon}</span>
                <div className="flex flex-col">
                  <span className="font-display text-display-md">{c.n}</span>
                  <span className="font-caption text-caption opacity-80">{c.label}</span>
                </div>
              </div>
            ))}
          </div>
        }
      />

      {/* 주제 탭 (스크롤해도 헤더 아래 고정) */}
      <div className="sticky top-[100px] z-20 bg-canvas/90 backdrop-blur border-b border-hairline-soft">
        <div className="max-w-[1280px] mx-auto px-lg py-sm overflow-x-auto">
          <div role="tablist" aria-label="도서관 주제" className="inline-flex items-center gap-xs bg-surface-2 p-xxs rounded-pill">
            {TABS.map((t) => (
              <button
                key={t.id}
                type="button"
                role="tab"
                aria-selected={tab === t.id}
                onClick={() => setTab(t.id)}
                className={`inline-flex items-center gap-xs whitespace-nowrap font-button text-button px-md py-xs min-h-10 rounded-pill transition-colors duration-state-change ${
                  tab === t.id ? "bg-surface-1 text-ink" : "text-ink-muted hover:text-ink"
                }`}
              >
                {t.label}
                <span className="font-mono text-mono text-ink-muted">{t.count}</span>
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="max-w-[1280px] mx-auto px-lg py-xxl flex flex-col gap-section">
        {/* 이번 주 추천 글 (전체 탭에서만) */}
        {tab === "all" && (
          <article className="relative overflow-hidden bg-inverse-canvas text-inverse-ink rounded-xxl grid grid-cols-1 lg:grid-cols-2">
            <div className="p-xl md:p-xxl flex flex-col gap-md justify-center">
              <span className="self-start font-caption text-caption bg-accent text-on-primary px-sm py-xxs rounded-pill">에디터 추천</span>
              <h2 className="font-display text-display-md-mobile md:text-display-md">{TRENDS[0].title}</h2>
              <p className="font-body text-body text-inverse-ink-muted">{TRENDS[0].summary}</p>
              <span className="font-caption text-caption text-inverse-ink-muted">
                {TRENDS[0].date} · {TRENDS[0].read} 읽기
              </span>
            </div>
            <div className="relative min-h-[220px] bg-inverse-ink/5 flex items-center justify-center" aria-hidden="true">
              <div className="absolute top-0 right-0 w-64 h-64 rounded-full bg-accent opacity-40 blur-3xl" />
              <span className="material-symbols-outlined relative text-accent" style={{ fontSize: "160px" }}>
                {TRENDS[0].icon}
              </span>
            </div>
          </article>
        )}

        {/* 수강생 후기 */}
        {show("reviews") && (
          <section className="flex flex-col gap-lg">
            <SectionHeader title="수강생 후기" more={tab === "all" ? "후기 전체 보기" : undefined} onMore={() => setTab("reviews")} />
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-lg">
              {REVIEWS.slice(0, limit(3)).map((r) => (
                <article key={r.title} className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-md justify-between hover:border-ink transition-colors duration-state-change">
                  <div className="flex flex-col gap-sm">
                    <div className="flex items-center justify-between">
                      <span className="font-caption text-caption bg-surface-2 text-ink px-sm py-xxs rounded-xs">{r.track}</span>
                      <Stars rating={r.rating} />
                    </div>
                    <h3 className="font-card text-card-title text-ink">{r.title}</h3>
                    <p className="font-body text-body-sm text-ink-muted">{r.body}</p>
                  </div>
                  <div className="flex items-center gap-sm pt-md border-t border-hairline-soft">
                    <span className="inline-flex items-center justify-center w-9 h-9 rounded-full bg-inverse-canvas text-inverse-ink font-body text-body-sm" aria-hidden="true">
                      {r.name[0]}
                    </span>
                    <div className="flex flex-col">
                      <span className="font-body text-body-sm text-ink">{r.name}</span>
                      <span className="font-caption text-caption text-ink-muted">{r.company}</span>
                    </div>
                  </div>
                </article>
              ))}
            </div>
          </section>
        )}

        {/* IT 트렌드 */}
        {show("trends") && (
          <section className="flex flex-col gap-lg">
            <SectionHeader title="최근 IT 트렌드" more={tab === "all" ? "트렌드 전체 보기" : undefined} onMore={() => setTab("trends")} />
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-lg">
              {TRENDS.slice(tab === "all" ? 1 : 0, tab === "all" ? 4 : undefined).map((t, i) => (
                <article key={t.title} className="group bg-surface-1 border border-hairline rounded-xl overflow-hidden flex flex-col hover:border-ink transition-colors duration-state-change">
                  <div
                    className={`relative h-40 flex items-center justify-center ${i % 2 === 0 ? "bg-surface-2" : "bg-inverse-canvas"}`}
                    aria-hidden="true"
                  >
                    <svg className="absolute inset-0 w-full h-full">
                      <defs>
                        <pattern id={`trend-dots-${i}`} width="16" height="16" patternUnits="userSpaceOnUse">
                          <circle cx="2" cy="2" r="1" className={i % 2 === 0 ? "fill-ink/15" : "fill-inverse-ink/20"} />
                        </pattern>
                      </defs>
                      <rect width="100%" height="100%" fill={`url(#trend-dots-${i})`} />
                    </svg>
                    <span
                      className="material-symbols-outlined relative text-accent transition-transform duration-surface-enter group-hover:scale-110"
                      style={{ fontSize: "64px" }}
                    >
                      {t.icon}
                    </span>
                  </div>
                  <div className="p-lg flex flex-col gap-sm flex-1">
                    <div className="flex items-center justify-between font-caption text-caption text-ink-muted">
                      <span className="text-accent">#{t.tag}</span>
                      <span>{t.date} · {t.read}</span>
                    </div>
                    <h3 className="font-body text-body-lg font-medium text-ink">{t.title}</h3>
                    <p className="font-body text-body-sm text-ink-muted">{t.summary}</p>
                  </div>
                </article>
              ))}
            </div>
          </section>
        )}

        {/* 추천 공고 */}
        {show("jobs") && (
          <section className="flex flex-col gap-lg">
            <SectionHeader title="커리어핏 추천 공고" more={tab === "all" ? "공고 전체 보기" : undefined} onMore={() => setTab("jobs")} />
            <ul className="bg-surface-1 border border-hairline rounded-xl divide-y divide-hairline-soft">
              {JOBS.slice(0, limit(4)).map((j) => (
                <li key={j.role} className="flex flex-col md:flex-row md:items-center gap-sm md:gap-lg px-lg py-md hover:bg-canvas/60 transition-colors duration-state-change">
                  <span className="inline-flex items-center justify-center w-12 h-12 rounded-lg bg-surface-2 font-display text-body-lg font-semibold text-ink shrink-0" aria-hidden="true">
                    {j.company[0]}
                  </span>
                  <div className="flex-1 flex flex-col gap-xxs">
                    <div className="flex flex-wrap items-center gap-xs">
                      <span className="font-body text-body-sm text-ink-muted">{j.company}</span>
                      {j.hot && (
                        <span className="font-caption text-caption bg-accent text-on-primary px-xs rounded-pill">수료생 우대</span>
                      )}
                    </div>
                    <span className="font-body text-body-lg text-ink">{j.role}</span>
                    <div className="flex flex-wrap gap-xxs pt-xxs">
                      {j.tags.map((tag) => (
                        <span key={tag} className="font-caption text-caption bg-canvas border border-hairline-soft text-ink-muted px-xs py-[2px] rounded-xs">
                          {tag}
                        </span>
                      ))}
                    </div>
                  </div>
                  <div className="flex md:flex-col items-center md:items-end gap-sm md:gap-xxs">
                    <span className={`font-mono text-mono ${j.dday <= 7 ? "text-accent" : "text-ink"}`}>D-{j.dday}</span>
                    <span className="font-caption text-caption text-ink-muted">{j.track} · {j.location}</span>
                  </div>
                </li>
              ))}
            </ul>
            <p className="font-caption text-caption text-ink-muted">* 기업명과 공고는 예시입니다. 실제 공고는 수강생 전용 채널에서 안내됩니다.</p>
          </section>
        )}

        {/* 취업지원 안내 */}
        <section className="bg-surface-2 rounded-xxl p-xl md:p-xxl flex flex-col md:flex-row md:items-center justify-between gap-lg">
          <div className="flex flex-col gap-xs">
            <h2 className="font-card text-card-title text-ink">추천 공고, 혼자 지원하지 마세요.</h2>
            <p className="font-body text-body text-ink-muted">취업지원팀이 서류 분석부터 기업 추천까지 함께합니다.</p>
          </div>
          <Link
            to="/career"
            className="shrink-0 inline-flex items-center justify-center gap-xs bg-primary text-on-primary font-button text-button px-lg py-sm min-h-12 rounded-md hover:opacity-90"
          >
            취업지원 알아보기
            <span className="material-symbols-outlined text-body-lg" aria-hidden="true">arrow_forward</span>
          </Link>
        </section>
      </div>
    </main>
  );
}
