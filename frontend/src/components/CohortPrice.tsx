import type { Cohort } from "../api/courses";
import { activeEarlyBirdPrice, formatDateTime, formatPrice } from "../utils/course";

// 기수 수강료. 얼리버드 기간(FR-EXT-02)이면 정가를 지우고 얼리버드 가격과 마감 시각을 함께 보여 준다.
// size "lg": 과정 상세·지원서 작성의 큰 가격, "sm": 과정 목록 카드

export default function CohortPrice({ cohort, size }: { cohort: Cohort; size: "lg" | "sm" }) {
  const earlyBird = activeEarlyBirdPrice(cohort);
  const priceClass =
    size === "lg" ? "font-headline text-headline text-ink tabular-nums" : "font-button text-button text-ink tabular-nums";

  if (earlyBird === null) return <span className={priceClass}>{formatPrice(cohort.price)}</span>;

  return (
    <span className={`inline-flex flex-col ${size === "lg" ? "items-end gap-xxs" : "items-end"}`}>
      <span className="font-caption text-caption text-ink-muted tabular-nums">
        <span className="text-ink">얼리버드</span> <s>{formatPrice(cohort.price)}</s>
      </span>
      <span className={priceClass}>{formatPrice(earlyBird)}</span>
      {size === "lg" && cohort.earlyBirdEndAt && (
        <span className="font-caption text-caption text-ink-muted tabular-nums">
          {formatDateTime(cohort.earlyBirdEndAt)}까지 결제 시
        </span>
      )}
    </span>
  );
}
