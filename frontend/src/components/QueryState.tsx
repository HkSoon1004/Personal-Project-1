import { errorMessage } from "../api/client";

// 서버에서 데이터를 받는 동안·실패했을 때 보여 줄 안내.
// Render 무료 서버는 쉬다가 깨어나는 데 1분쯤 걸릴 수 있어서, 기다리는 중이라는 걸 알려 준다.

export function LoadingState({ label = "과정 정보를 불러오는 중이에요." }: { label?: string }) {
  return (
    <div role="status" className="flex flex-col items-center gap-xs py-xxl text-center">
      <span className="material-symbols-outlined text-ink-muted animate-spin" aria-hidden="true">progress_activity</span>
      <p className="font-body text-body text-ink-muted">{label}</p>
      <p className="font-caption text-caption text-ink-tertiary">서버가 깨어나는 중이면 1분 정도 걸릴 수 있어요.</p>
    </div>
  );
}

export function ErrorState({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  return (
    <div role="alert" className="flex flex-col items-center gap-md py-xxl text-center">
      <p className="font-body text-body text-ink-muted">{errorMessage(error)}</p>
      <button
        type="button"
        onClick={onRetry}
        className="inline-flex items-center justify-center bg-surface-1 text-ink border border-hairline font-button text-button px-md py-sm min-h-10 rounded-md hover:bg-surface-2"
      >
        다시 시도
      </button>
    </div>
  );
}
