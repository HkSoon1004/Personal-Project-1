import type { ReactNode } from "react";

// 회원가입(U-04)과 마이페이지 내 정보(U-07)가 함께 쓰는 입력 칸 모양

export const inputClass =
  "w-full bg-surface-1 border border-hairline rounded-md px-sm py-sm min-h-11 font-body text-body text-ink placeholder:text-ink-muted focus:border-ink focus:ring-0";

/** 입력 칸 옆에 붙는 버튼 (중복확인, 주소 검색) */
export const sideButtonClass =
  "shrink-0 inline-flex items-center justify-center border border-hairline bg-surface-1 font-button text-button text-ink px-md min-h-11 rounded-md hover:bg-surface-2 disabled:opacity-60 disabled:cursor-not-allowed";

type FieldProps = {
  id: string;
  label: string;
  required?: boolean;
  hint?: ReactNode;
  children: ReactNode;
};

/** 라벨 + 입력 칸 + 안내 문구 한 묶음 */
export function Field({ id, label, required, hint, children }: FieldProps) {
  return (
    <div className="flex flex-col gap-xs">
      <label htmlFor={id} className="font-body text-body-sm text-ink">
        {label}
        {required && " *"}
      </label>
      {children}
      {hint}
    </div>
  );
}
