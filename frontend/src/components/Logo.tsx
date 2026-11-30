type LogoProps = {
  size?: "sm" | "md";
};

// 커리어핏 로고
// 마크: 한 단씩 높아지는 계단(성장) 맨 위에 사람(점)이 올라선 모양. 마지막 계단은 강조색(=Fit).
// 링크에 마우스를 올리면 점이 폴짝 뛰어오른다(group-hover).
export default function Logo({ size = "md" }: LogoProps) {
  const mark = size === "sm" ? "w-6 h-6" : "w-8 h-8";
  const word = size === "sm" ? "text-button" : "text-subhead font-semibold";
  return (
    <span className="group inline-flex items-center gap-xs">
      <svg viewBox="0 0 32 32" className={`${mark} shrink-0`} aria-hidden="true">
        <rect width="32" height="32" rx="8" className="fill-primary" />
        <rect x="5" y="20" width="6.5" height="7" rx="1.5" className="fill-on-primary/35" />
        <rect x="12.75" y="15" width="6.5" height="12" rx="1.5" className="fill-on-primary/65" />
        <rect
          x="20.5"
          y="10"
          width="6.5"
          height="17"
          rx="1.5"
          className="fill-accent [transform-box:fill-box] origin-bottom transition-transform duration-surface-enter ease-surface-enter group-hover:scale-y-110"
        />
        <circle
          cx="23.75"
          cy="5.6"
          r="2.6"
          className="fill-on-primary transition-transform duration-surface-enter ease-surface-enter group-hover:-translate-y-[3px]"
        />
      </svg>
      <span className={`font-display ${word} text-ink tracking-tight`}>
        커리어<span className="text-accent">핏</span>
      </span>
    </span>
  );
}
