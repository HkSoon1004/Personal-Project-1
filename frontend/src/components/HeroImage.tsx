// 커리어핏 대표 이미지 (메인 Hero)
// 6개월 동안 한 달씩 올라가는 성장 막대 + 마지막 달의 "현업 합류" 체크로 "커리어에 맞춰진다(Fit)"를 표현한다.
// 색은 tailwind 디자인 토큰 클래스(fill-*, stroke-*)만 사용한다.

const MONTHS = [1, 2, 3, 4, 5, 6];
const BAR_HEIGHTS = [40, 64, 92, 124, 160, 200];
const BAR_WIDTH = 56;
const BAR_GAP = 12;
const BASE_X = 40;
const BASE_Y = 280;

export default function HeroImage() {
  const bars = MONTHS.map((month, i) => {
    const x = BASE_X + i * (BAR_WIDTH + BAR_GAP);
    const h = BAR_HEIGHTS[i];
    return { month, x, y: BASE_Y - h, h, last: i === MONTHS.length - 1 };
  });
  const tops = bars.map((b) => `${b.x + BAR_WIDTH / 2},${b.y}`).join(" ");
  const lastBar = bars[bars.length - 1];
  const badgeX = lastBar.x + BAR_WIDTH / 2;

  return (
    <div className="w-full bg-surface-2 border border-hairline rounded-xl overflow-hidden">
      <svg
        viewBox="0 0 560 320"
        className="w-full h-auto block"
        role="img"
        aria-label="커리어핏 대표 이미지: 6개월 동안 단계적으로 성장해 현업에 합류하는 과정을 나타낸 그래프"
      >
        {/* 배경 가이드 라인 */}
        {[120, 180, 240].map((y) => (
          <line key={y} x1="24" x2="536" y1={y} y2={y} className="stroke-hairline-soft" strokeWidth="1" />
        ))}
        <line x1="24" x2="536" y1={BASE_Y} y2={BASE_Y} className="stroke-hairline" strokeWidth="1.5" />

        {/* 워드마크 */}
        <text x="40" y="62" className="fill-ink font-display" fontSize="30" fontWeight="600" letterSpacing="-0.8">
          CareerFit
        </text>
        <text x="40" y="88" className="fill-ink-muted font-display" fontSize="14">
          6개월, 현업에 맞춰지는 성장 곡선
        </text>

        {/* 월별 성장 막대 */}
        {bars.map((b) => (
          <g key={b.month}>
            <rect
              x={b.x}
              y={b.y}
              width={BAR_WIDTH}
              height={b.h}
              rx="8"
              className={b.last ? "fill-accent" : "fill-surface-1 stroke-hairline"}
              strokeWidth={b.last ? 0 : 1}
            />
            <text
              x={b.x + BAR_WIDTH / 2}
              y={BASE_Y + 22}
              textAnchor="middle"
              className={b.last ? "fill-ink font-mono" : "fill-ink-muted font-mono"}
              fontSize="12"
            >
              {b.month}개월
            </text>
          </g>
        ))}

        {/* 성장 경로 */}
        <polyline points={tops} fill="none" className="stroke-ink" strokeWidth="2" strokeDasharray="5 5" />
        {bars.slice(0, -1).map((b) => (
          <circle key={b.month} cx={b.x + BAR_WIDTH / 2} cy={b.y} r="4" className="fill-ink" />
        ))}

        {/* 현업 합류 배지 */}
        <circle cx={badgeX} cy={lastBar.y} r="20" className="fill-ink" />
        <polyline
          points={`${badgeX - 8},${lastBar.y} ${badgeX - 2},${lastBar.y + 6} ${badgeX + 9},${lastBar.y - 6}`}
          fill="none"
          className="stroke-inverse-ink"
          strokeWidth="3"
          strokeLinecap="round"
          strokeLinejoin="round"
        />

        {/* 결과 카드 */}
        <g transform="translate(452 132)">
          <rect width="92" height="64" rx="10" className="fill-surface-1 stroke-hairline" strokeWidth="1" />
          <text x="12" y="26" className="fill-ink-muted font-display" fontSize="12">
            수료 후
          </text>
          <text x="12" y="48" className="fill-ink font-display" fontSize="16" fontWeight="600">
            현업 합류
          </text>
        </g>
        <line x1={badgeX + 20} x2="452" y1={lastBar.y + 8} y2="150" className="stroke-hairline" strokeWidth="1.5" />
      </svg>
    </div>
  );
}
