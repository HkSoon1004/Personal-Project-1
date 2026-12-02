import type { ReactNode } from "react";

// 관리자 등록·수정 폼(A-02 과정, A-03 기수)에서 함께 쓰는 입력 요소

export const inputClass =
  "w-full bg-surface-1 border border-hairline rounded-md px-sm py-xs min-h-10 font-body text-body-sm text-ink focus:border-ink focus:ring-0";

export const textareaClass =
  "w-full bg-surface-1 border border-hairline rounded-md p-sm font-body text-body-sm text-ink focus:border-ink focus:ring-0";

export const primaryButtonClass =
  "inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md hover:opacity-90 disabled:opacity-50 disabled:cursor-not-allowed";

export const secondaryButtonClass =
  "inline-flex items-center justify-center bg-surface-1 text-ink border border-hairline font-button text-button px-md py-sm min-h-10 rounded-md hover:bg-surface-2";

/** 라벨 + 입력칸. required면 라벨 끝에 *를 붙인다. */
export function Field({ id, label, required, children }: { id: string; label: string; required?: boolean; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-xs">
      <label htmlFor={id} className="font-caption text-caption text-ink">
        {label}
        {required && " *"}
      </label>
      {children}
    </div>
  );
}

/** 저장 결과 안내. 오류는 role=alert로 화면 읽기 프로그램에도 바로 알린다. */
export function FormMessage({ error, success }: { error?: string | null; success?: string | null }) {
  if (error) {
    return (
      <p role="alert" className="font-body text-body-sm text-semantic-error">
        {error}
      </p>
    );
  }
  if (success) {
    return (
      <p role="status" className="font-body text-body-sm text-semantic-success">
        {success}
      </p>
    );
  }
  return null;
}

type RowField<T> = { key: keyof T & string; label: string; multiline?: boolean };

/**
 * 같은 모양의 항목을 여러 개 넣는 편집기 (핵심 수치, 커리큘럼, FAQ).
 * 각 줄의 칸은 fields로 정하고, + 추가 / 삭제 버튼으로 줄을 늘리고 줄인다.
 */
export function RowsEditor<T extends Record<string, string>>({
  idPrefix,
  label,
  rows,
  fields,
  emptyRow,
  maxRows,
  onChange,
}: {
  idPrefix: string;
  label: string;
  rows: T[];
  fields: RowField<T>[];
  emptyRow: T;
  maxRows: number;
  onChange: (rows: T[]) => void;
}) {
  const update = (index: number, key: keyof T, value: string) =>
    onChange(rows.map((row, i) => (i === index ? { ...row, [key]: value } : row)));

  return (
    <fieldset className="flex flex-col gap-xs">
      <div className="flex items-center justify-between">
        <legend className="font-caption text-caption text-ink">{label}</legend>
        {rows.length < maxRows && (
          <button type="button" onClick={() => onChange([...rows, emptyRow])} className="font-caption text-caption text-ink underline">
            + {label} 추가
          </button>
        )}
      </div>
      {rows.length === 0 && <p className="font-caption text-caption text-ink-muted">아직 없어요.</p>}
      {rows.map((row, index) => (
        <div key={index} className="bg-canvas border border-hairline-soft rounded-md p-sm flex flex-col gap-xs">
          {fields.map((field) => {
            const id = `${idPrefix}-${index}-${field.key}`;
            return (
              <div key={field.key} className="flex flex-col gap-xxs">
                <label htmlFor={id} className="font-caption text-caption text-ink-muted">
                  {field.label}
                </label>
                {field.multiline ? (
                  <textarea id={id} rows={2} value={row[field.key]} onChange={(e) => update(index, field.key, e.target.value)} className={textareaClass} />
                ) : (
                  <input id={id} type="text" value={row[field.key]} onChange={(e) => update(index, field.key, e.target.value)} className={inputClass} />
                )}
              </div>
            );
          })}
          <button
            type="button"
            onClick={() => onChange(rows.filter((_, i) => i !== index))}
            className="self-end font-caption text-caption text-ink-muted hover:text-ink"
          >
            삭제
          </button>
        </div>
      ))}
    </fieldset>
  );
}
