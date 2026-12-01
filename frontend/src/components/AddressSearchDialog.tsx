import { useEffect, useRef, useState } from "react";
import { embedPostcode, type PostcodeResult } from "../hooks/postcode";

type AddressSearchDialogProps = {
  onSelect: (data: PostcodeResult) => void;
  onClose: () => void;
};

/**
 * 주소 검색 창. 새 창(팝업) 대신 화면 위에 띄운다.
 * 팝업은 휴대폰 브라우저나 팝업 차단 설정에서 막히는 경우가 많기 때문이다.
 */
export default function AddressSearchDialog({ onSelect, onClose }: AddressSearchDialogProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const [error, setError] = useState("");

  // 최신 콜백을 ref에 담아 두면, 부모가 다시 그려져도 검색 화면을 새로 띄우지 않는다.
  const onSelectRef = useRef(onSelect);
  const onCloseRef = useRef(onClose);
  useEffect(() => {
    onSelectRef.current = onSelect;
    onCloseRef.current = onClose;
  });

  useEffect(() => {
    const container = containerRef.current;
    if (!container) return;
    let active = true;
    embedPostcode(container, (data) => {
      onSelectRef.current(data);
      onCloseRef.current();
    }).catch((e: Error) => {
      if (active) setError(e.message);
    });
    return () => {
      active = false;
      container.replaceChildren();
    };
  }, []);

  // Esc 키로 닫는다.
  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") onCloseRef.current();
    };
    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  }, []);

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-md">
      <div className="absolute inset-0 bg-inverse-canvas/60" onClick={onClose} aria-hidden="true" />
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="address-search-title"
        className="relative w-full max-w-lg bg-surface-1 border border-hairline rounded-xl overflow-hidden flex flex-col"
      >
        <div className="flex items-center justify-between px-md py-sm border-b border-hairline-soft">
          <h2 id="address-search-title" className="font-card text-card-title text-ink">주소 검색</h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="닫기"
            className="inline-flex items-center justify-center w-10 h-10 rounded-md text-ink hover:bg-surface-2"
          >
            <span className="material-symbols-outlined" aria-hidden="true">close</span>
          </button>
        </div>
        {error ? (
          <p role="alert" className="p-md font-body text-body-sm text-semantic-error">
            {error} 우편번호와 주소를 직접 입력해 주세요.
          </p>
        ) : (
          <div ref={containerRef} className="h-[470px] max-h-[70vh]" />
        )}
      </div>
    </div>
  );
}
