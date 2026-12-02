import heroLarge from "../assets/home-hero-1440.jpg";
import heroSmall from "../assets/home-hero-800.jpg";

// 메인 첫 화면(어두운 영역) 오른쪽 사진 + 그 위에 떠 있는 카드 3개
// 사진: AI 이미지 생성 도구로 만든 수강생 사진. 원본 careerfit-mainpage.png(2272x1888)에서
//       오른쪽 아래 생성 도구 표시가 들어가지 않게 (0,138)부터 2100x1750을 잘라 웹용 크기로 줄인 JPEG다.
//       표시를 지운 대신 사진 아래에 "AI로 생성된 이미지입니다" 문구를 보여 준다.
// 카드: 커리어핏에서 겪게 될 순간(멘토 코드 리뷰 → PR 머지 → 회사 합격)을 HTML로 띄운다.
// 화면 폭에 맞는 사진만 내려받도록 srcSet을 쓰고, 첫 화면에 바로 보이므로 먼저 불러온다(fetchPriority).

export default function HeroPhoto() {
  return (
    <figure className="flex flex-col gap-xs">
      <div className="relative">
        <img
          src={heroLarge}
          srcSet={`${heroSmall} 800w, ${heroLarge} 1440w`}
          sizes="(min-width: 1024px) 600px, 100vw"
          width={1440}
          height={1200}
          fetchPriority="high"
          alt="노트북 화면의 코드를 함께 보며 이야기하는 수강생 세 명"
          className="w-full h-auto rounded-xl border border-inverse-ink/15"
        />
        {/* 사진 아래쪽을 살짝 어둡게 해서 어두운 배경과 이어지게 한다 */}
        <div className="absolute inset-0 rounded-xl bg-gradient-to-t from-inverse-canvas/50 via-transparent to-transparent pointer-events-none" aria-hidden="true" />

        {/* 떠 있는 카드: 작은 화면에서는 사진을 가리지 않도록 숨긴다 */}
        <div aria-hidden="true" className="hidden sm:block">
          {/* 멘토 코드 리뷰 (왼쪽 위) */}
          <div className="absolute -left-6 top-8 w-56 bg-inverse-canvas/85 backdrop-blur border border-inverse-ink/20 rounded-lg p-sm flex flex-col gap-xs">
            <div className="flex items-center gap-xs">
              <span className="w-7 h-7 rounded-full bg-accent text-on-primary inline-flex items-center justify-center">
                <span className="material-symbols-outlined text-body-sm">check</span>
              </span>
              <span className="flex flex-col">
                <span className="font-caption text-caption text-inverse-ink font-semibold">멘토 코드 리뷰</span>
                <span className="font-caption text-caption text-inverse-ink-muted">OrderService.java · 2분 전</span>
              </span>
            </div>
            <div className="flex items-end justify-between gap-sm">
              <span className="flex-1 flex flex-col gap-xxs">
                <span className="h-1.5 w-full rounded-pill bg-inverse-ink/25" />
                <span className="h-1.5 w-2/3 rounded-pill bg-inverse-ink/15" />
              </span>
              <span className="font-mono text-mono bg-accent text-on-primary px-xs rounded-xs">LGTM</span>
            </div>
          </div>

          {/* 취업 합격 안내 (오른쪽 위) */}
          <div className="absolute -right-4 -top-6 bg-surface-1 text-ink rounded-lg px-md py-sm flex items-center gap-sm">
            <span className="w-8 h-8 rounded-full bg-semantic-success text-on-primary inline-flex items-center justify-center shrink-0">
              <span className="material-symbols-outlined text-body-lg">check</span>
            </span>
            <span className="flex flex-col">
              <span className="font-body text-body-sm font-semibold">회사 합격을 축하해요!</span>
              <span className="font-caption text-caption text-ink-muted">이제 꿈을 펼쳐보세요.</span>
            </span>
          </div>

          {/* PR 머지 (왼쪽 아래) */}
          <span className="absolute -left-4 bottom-10 inline-flex items-center gap-xs bg-accent text-on-primary rounded-pill px-md py-xs font-mono text-mono">
            <span className="w-2 h-2 rounded-full bg-on-primary" />
            PR #128 merged
          </span>
        </div>
      </div>
      {/* 생성 도구 표시를 잘라 낸 대신, AI로 만든 이미지라는 사실을 글로 알린다 */}
      <figcaption className="self-end font-caption text-caption text-inverse-ink-muted">AI로 생성된 이미지입니다</figcaption>
    </figure>
  );
}
