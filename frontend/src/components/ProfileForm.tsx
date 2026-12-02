import { useRef, useState, type FormEvent } from "react";
import { updateMe, type Member, type ProfileInput } from "../api/auth";
import { errorMessage } from "../api/client";
import { useAuth } from "../hooks/useAuth";
import { toAddress, type PostcodeResult } from "../hooks/postcode";
import AddressSearchDialog from "./AddressSearchDialog";
import { Field, inputClass, sideButtonClass } from "./FormField";

// U-07 마이페이지의 "내 정보" (FR-MEM-04). 이름·연락처·주소만 바꿀 수 있다.
// 아이디·이메일은 읽기 전용으로 보여 준다. 입력값 규칙은 회원가입과 같고, 서버가 최종으로 검사한다.

/** "01012345678" → "010-1234-5678". 저장된 값은 숫자만이라 보기 좋게 바꿔서 입력 칸에 채운다. */
function formatPhone(digits: string): string {
  if (digits.length === 11) return `${digits.slice(0, 3)}-${digits.slice(3, 7)}-${digits.slice(7)}`;
  if (digits.length === 10) return `${digits.slice(0, 3)}-${digits.slice(3, 6)}-${digits.slice(6)}`;
  return digits;
}

function toForm(member: Member): ProfileInput {
  return {
    name: member.name,
    phone: formatPhone(member.phone),
    zipCode: member.zipCode,
    address: member.address,
    addressDetail: member.addressDetail ?? "",
  };
}

export default function ProfileForm({ member }: { member: Member }) {
  const { setMember } = useAuth();
  const [form, setForm] = useState<ProfileInput>(() => toForm(member));
  const [submitting, setSubmitting] = useState(false);
  const [result, setResult] = useState<{ tone: "success" | "error"; message: string } | null>(null);
  const [addressSearchOpen, setAddressSearchOpen] = useState(false);
  const addressDetailRef = useRef<HTMLInputElement>(null);

  const update = (key: keyof ProfileInput) => (event: { target: { value: string } }) => {
    const value = event.target.value;
    setForm((prev) => ({ ...prev, [key]: value }));
    setResult(null);
  };

  const handleAddressSelect = (data: PostcodeResult) => {
    setForm((prev) => ({ ...prev, zipCode: data.zonecode, address: toAddress(data) }));
    setResult(null);
    setTimeout(() => addressDetailRef.current?.focus());
  };

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setSubmitting(true);
    setResult(null);
    try {
      const saved = await updateMe(form);
      // 헤더 등 다른 화면도 바뀐 이름을 쓰도록 로그인 상태의 회원 정보를 바꾼다.
      setMember(saved);
      setForm(toForm(saved));
      setResult({ tone: "success", message: "내 정보를 저장했어요." });
    } catch (e) {
      setResult({ tone: "error", message: errorMessage(e) });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <>
      <form onSubmit={handleSubmit} className="bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-md">
        <div className="grid grid-cols-1 md:grid-cols-2 gap-md">
          <Field id="profile-login-id" label="아이디">
            <input id="profile-login-id" type="text" value={member.loginId} readOnly disabled className={`${inputClass} bg-surface-2 text-ink-muted`} />
          </Field>
          <Field id="profile-email" label="이메일">
            <input id="profile-email" type="email" value={member.email} readOnly disabled className={`${inputClass} bg-surface-2 text-ink-muted`} />
          </Field>
        </div>

        <Field id="profile-name" label="이름" required>
          <input
            id="profile-name"
            type="text"
            required
            autoComplete="name"
            value={form.name}
            onChange={update("name")}
            className={inputClass}
          />
        </Field>

        <Field id="profile-phone" label="연락처" required>
          <input
            id="profile-phone"
            type="tel"
            required
            autoComplete="tel"
            placeholder="010-1234-5678"
            value={form.phone}
            onChange={update("phone")}
            className={inputClass}
          />
        </Field>

        <Field id="profile-zip-code" label="주소" required>
          <div className="flex flex-col gap-xs">
            <div className="flex gap-xs">
              <input
                id="profile-zip-code"
                type="text"
                inputMode="numeric"
                required
                autoComplete="postal-code"
                placeholder="우편번호 (5자리)"
                value={form.zipCode}
                onChange={update("zipCode")}
                className={`${inputClass} sm:max-w-40`}
              />
              <button type="button" onClick={() => setAddressSearchOpen(true)} className={sideButtonClass}>
                주소 검색
              </button>
            </div>
            <input
              type="text"
              required
              autoComplete="address-line1"
              aria-label="기본 주소"
              placeholder="기본 주소"
              value={form.address}
              onChange={update("address")}
              className={inputClass}
            />
            <input
              ref={addressDetailRef}
              type="text"
              autoComplete="address-line2"
              aria-label="상세 주소"
              placeholder="상세 주소 (선택)"
              value={form.addressDetail}
              onChange={update("addressDetail")}
              className={inputClass}
            />
          </div>
        </Field>

        <div className="flex flex-col md:flex-row md:items-center md:justify-end gap-sm pt-md border-t border-hairline-soft">
          {result && (
            <p
              role={result.tone === "error" ? "alert" : "status"}
              className={`font-body text-body-sm ${result.tone === "error" ? "text-semantic-error" : "text-semantic-success"}`}
            >
              {result.message}
            </p>
          )}
          <button
            type="submit"
            disabled={submitting}
            className="inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-lg py-sm min-h-11 rounded-md hover:opacity-90 disabled:opacity-60 disabled:cursor-not-allowed"
          >
            {submitting ? "저장 중..." : "저장하기"}
          </button>
        </div>
      </form>

      {/* 검색 창 안의 버튼이 폼을 제출하지 않도록 폼 바깥에 그린다. */}
      {addressSearchOpen && (
        <AddressSearchDialog onSelect={handleAddressSelect} onClose={() => setAddressSearchOpen(false)} />
      )}
    </>
  );
}
