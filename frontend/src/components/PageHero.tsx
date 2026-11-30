import type { ReactNode } from "react";

// 안내 페이지(취업지원·도서관·내일배움카드) 상단 영역
// 메인 첫 화면(HomeIntro)과 같은 어두운 배경 + 점 무늬 + 강조색 빛 번짐을 쓴다.

type PageHeroProps = {
  eyebrow: string;
  title: ReactNode;
  description: ReactNode;
  /** 제목 아래 버튼 등 */
  actions?: ReactNode;
  /** 오른쪽 시각 요소 (데스크톱에서만 보인다) */
  aside?: ReactNode;
  /** 하단 띠(숫자 지표 등) */
  footer?: ReactNode;
};

export default function PageHero({ eyebrow, title, description, actions, aside, footer }: PageHeroProps) {
  return (
    <section className="relative overflow-hidden bg-inverse-canvas text-inverse-ink">
      <svg className="absolute inset-0 w-full h-full" aria-hidden="true">
        <defs>
          <pattern id="page-hero-dots" width="28" height="28" patternUnits="userSpaceOnUse">
            <circle cx="2" cy="2" r="1.2" className="fill-inverse-ink/20" />
          </pattern>
        </defs>
        <rect width="100%" height="100%" fill="url(#page-hero-dots)" />
      </svg>
      <div
        className="absolute -top-40 -right-40 w-[520px] h-[520px] rounded-full bg-accent opacity-25 blur-3xl"
        aria-hidden="true"
      />

      <div className="relative max-w-[1280px] mx-auto px-lg py-section flex flex-col gap-xxl">
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-xxl items-center">
          <div className={`${aside ? "lg:col-span-7" : "lg:col-span-9"} flex flex-col items-start gap-lg`}>
            <span className="font-mono text-mono text-accent tracking-widest uppercase">{eyebrow}</span>
            <h1 className="font-display text-display-lg-mobile md:text-display-lg text-inverse-ink">{title}</h1>
            <p className="font-body text-body-lg text-inverse-ink-muted max-w-2xl">{description}</p>
            {actions && <div className="flex flex-wrap items-center gap-sm pt-xs">{actions}</div>}
          </div>
          {aside && <div className="hidden lg:block lg:col-span-5">{aside}</div>}
        </div>
        {footer}
      </div>
    </section>
  );
}

/** 어두운 배경 위 주 버튼 / 보조 버튼 스타일 */
export const heroPrimaryButton =
  "inline-flex items-center justify-center gap-xs bg-accent text-on-primary font-button text-button px-lg py-sm min-h-12 rounded-md transition-opacity duration-state-change hover:opacity-90 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent focus-visible:ring-offset-2 focus-visible:ring-offset-inverse-canvas";
export const heroSecondaryButton =
  "inline-flex items-center justify-center gap-xs border border-inverse-ink/30 text-inverse-ink font-button text-button px-lg py-sm min-h-12 rounded-md transition-colors duration-state-change hover:bg-inverse-ink/10 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inverse-ink";

/** 어두운 배경 하단의 숫자 지표 띠 */
export function HeroStats({ stats }: { stats: { value: string; label: string }[] }) {
  return (
    <dl className="grid grid-cols-2 md:grid-cols-4 gap-lg pt-lg border-t border-inverse-ink/15">
      {stats.map((stat) => (
        <div key={stat.label} className="flex flex-col gap-xxs">
          <dt className="order-2 font-caption text-caption text-inverse-ink-muted">{stat.label}</dt>
          <dd className="order-1 font-display text-display-md-mobile md:text-display-md text-inverse-ink tabular-nums">
            {stat.value}
          </dd>
        </div>
      ))}
    </dl>
  );
}
