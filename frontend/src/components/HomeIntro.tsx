// 메인 첫 화면(스크롤 최상단) 소개 영역
// 어두운 배경 + 점 무늬 + 강조색 빛 번짐 + 큰 워드마크로 첫인상을 만들고,
// 오른쪽에는 HeroImage와 같은 "6개월 성장 막대" 모티프를 반복해 브랜드를 통일한다.
// 색은 디자인 토큰 클래스(투명도 수식어 포함)만 사용한다.

const TRACKS = ["백엔드", "프론트엔드", "UI/UX 디자인", "PM"];

const STATS = [
  { value: "1,200+", label: "누적 수료생" },
  { value: "94.2%", label: "수료율 (지난 기수)" },
  { value: "80명", label: "현업 멘토" },
  { value: "4개", label: "직무 트랙" },
];

const BAR_HEIGHTS = [22, 34, 48, 62, 78, 100]; // 1~6개월, 마지막 막대 기준 %

export default function HomeIntro() {
  return (
    <section className="relative overflow-hidden bg-inverse-canvas text-inverse-ink">
      {/* 배경: 점 무늬 */}
      <svg className="absolute inset-0 w-full h-full" aria-hidden="true">
        <defs>
          <pattern id="intro-dots" width="28" height="28" patternUnits="userSpaceOnUse">
            <circle cx="2" cy="2" r="1.2" className="fill-inverse-ink/20" />
          </pattern>
        </defs>
        <rect width="100%" height="100%" fill="url(#intro-dots)" />
      </svg>
      {/* 배경: 강조색 빛 번짐 */}
      <div
        className="absolute -top-40 -right-40 w-[560px] h-[560px] rounded-full bg-accent opacity-30 blur-3xl"
        aria-hidden="true"
      />
      <div
        className="absolute -bottom-48 -left-32 w-[420px] h-[420px] rounded-full bg-accent opacity-10 blur-3xl"
        aria-hidden="true"
      />
      {/* 배경: 큰 워드마크 */}
      <span
        className="absolute -bottom-6 lg:-bottom-12 right-0 left-0 text-center font-display font-semibold leading-none tracking-tighter whitespace-nowrap text-[72px] md:text-[180px] lg:text-[260px] text-inverse-ink/[0.04] select-none pointer-events-none"
        aria-hidden="true"
      >
        CareerFit
      </span>

      <div className="relative max-w-[1280px] mx-auto px-lg pt-section pb-xxl lg:min-h-[680px] flex flex-col justify-between gap-xxl">
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-xxl items-center">
          {/* 왼쪽: 메시지 */}
          <div className="lg:col-span-7 flex flex-col items-start gap-lg">
            <span className="inline-flex items-center gap-xs border border-inverse-ink/20 bg-inverse-ink/5 px-sm py-xxs rounded-pill font-caption text-caption text-inverse-ink">
              <span className="w-2 h-2 rounded-full bg-accent animate-pulse" aria-hidden="true" />
              2027년 1월 개강 · 백엔드 12기 모집중
            </span>
            <h1 className="font-display text-display-lg-mobile md:text-display-lg lg:text-display-xl text-inverse-ink">
              커리어에 꼭 맞는
              <br />
              <span className="text-accent">6개월</span>을 설계합니다.
            </h1>
            <p className="font-body text-body-lg text-inverse-ink-muted max-w-xl">
              현업 멘토의 코드 리뷰와 실전 팀 프로젝트로, 수료하는 날 바로 일할 수 있는 실력을 만듭니다.
            </p>
            <ul className="flex flex-wrap gap-xs" aria-label="직무 트랙">
              {TRACKS.map((track) => (
                <li
                  key={track}
                  className="font-caption text-caption text-inverse-ink border border-inverse-ink/20 px-sm py-xxs rounded-pill"
                >
                  {track}
                </li>
              ))}
            </ul>
            <div className="flex flex-wrap items-center gap-sm pt-xs">
              <a
                href="#recruiting-cohorts"
                className="inline-flex items-center justify-center gap-xs bg-accent text-on-primary font-button text-button px-lg py-sm min-h-12 rounded-md transition-opacity duration-state-change hover:opacity-90 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent focus-visible:ring-offset-2 focus-visible:ring-offset-inverse-canvas"
              >
                <span>모집 중인 과정 보기</span>
                <span className="material-symbols-outlined text-body-lg" aria-hidden="true">arrow_downward</span>
              </a>
              <a
                href="#faq"
                className="inline-flex items-center justify-center border border-inverse-ink/30 text-inverse-ink font-button text-button px-lg py-sm min-h-12 rounded-md transition-colors duration-state-change hover:bg-inverse-ink/10 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inverse-ink"
              >
                자주 묻는 질문
              </a>
            </div>
          </div>

          {/* 오른쪽: 6개월 성장 막대 + 모집 카드 (데스크톱에서만) */}
          <div className="hidden lg:block lg:col-span-5" aria-hidden="true">
            <div className="relative h-[380px]">
              <div className="absolute inset-x-0 bottom-0 h-full flex items-end gap-sm">
                {BAR_HEIGHTS.map((h, i) => {
                  const last = i === BAR_HEIGHTS.length - 1;
                  return (
                    <div key={h} className="flex-1 flex flex-col items-center gap-xs h-full justify-end">
                      <div
                        className={`w-full rounded-t-lg ${
                          last ? "bg-accent" : "bg-inverse-ink/10 border border-inverse-ink/15"
                        }`}
                        style={{ height: `${h}%` }}
                      />
                      <span className={`font-mono text-mono ${last ? "text-inverse-ink" : "text-inverse-ink-muted"}`}>
                        {i + 1}M
                      </span>
                    </div>
                  );
                })}
              </div>
              {/* 모집 카드 */}
              <div className="absolute top-0 left-0 bg-inverse-canvas/80 backdrop-blur border border-inverse-ink/15 rounded-lg p-md flex flex-col gap-xs w-56">
                <span className="font-caption text-caption text-inverse-ink-muted">백엔드 자바 스프링 · 12기</span>
                <span className="font-card text-card-title text-inverse-ink">남은 자리 8석</span>
                <div className="h-1.5 w-full rounded-pill bg-inverse-ink/15 overflow-hidden">
                  <div className="h-full bg-accent rounded-pill" style={{ width: `${(22 / 30) * 100}%` }} />
                </div>
                <span className="font-caption text-caption text-inverse-ink-muted tabular-nums">모집 마감 2026.12.15</span>
              </div>
            </div>
          </div>
        </div>

        {/* 하단: 숫자로 보는 커리어핏 */}
        <dl className="grid grid-cols-2 md:grid-cols-4 gap-lg pt-lg border-t border-inverse-ink/15">
          {STATS.map((stat) => (
            <div key={stat.label} className="flex flex-col gap-xxs">
              <dt className="order-2 font-caption text-caption text-inverse-ink-muted">{stat.label}</dt>
              <dd className="order-1 font-display text-display-md-mobile md:text-display-md text-inverse-ink tabular-nums">
                {stat.value}
              </dd>
            </div>
          ))}
        </dl>
      </div>
    </section>
  );
}
