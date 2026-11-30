// 질문을 누르면 답변이 펼쳐지는 FAQ 목록 (details/summary 기반, JS 없이 동작)
// 메인 FAQ, 내일배움카드 페이지 등에서 함께 쓴다.

export type Faq = { q: string; a: string };

export default function FaqList({ items }: { items: Faq[] }) {
  return (
    <div className="bg-surface-1 border border-hairline rounded-lg divide-y divide-hairline-soft">
      {items.map((item) => (
        <details key={item.q} className="group">
          <summary className="flex items-center justify-between gap-md cursor-pointer list-none px-lg py-md rounded-lg hover:bg-canvas/60 transition-colors duration-state-change [&::-webkit-details-marker]:hidden">
            <span className="flex items-start gap-sm">
              <span className="font-mono text-mono text-accent pt-xxs" aria-hidden="true">Q</span>
              <span className="font-body text-body text-ink">{item.q}</span>
            </span>
            <span
              className="material-symbols-outlined text-ink-muted shrink-0 transition-transform duration-state-change group-open:rotate-180"
              aria-hidden="true"
            >
              expand_more
            </span>
          </summary>
          <div className="flex items-start gap-sm px-lg pb-lg">
            <span className="font-mono text-mono text-ink-muted pt-xxs" aria-hidden="true">A</span>
            <p className="font-body text-body-sm text-ink-muted">{item.a}</p>
          </div>
        </details>
      ))}
    </div>
  );
}
