import { useEffect, useRef, useState, type FormEvent, type ReactNode } from "react";
import { Link, Navigate, useNavigate } from "react-router";
import { isEmailAvailable, isLoginIdAvailable, signup, type SignupInput } from "../api/auth";
import { ApiError, errorMessage } from "../api/client";
import AddressSearchDialog from "../components/AddressSearchDialog";
import { loadPostcode, toAddress, type PostcodeResult } from "../hooks/postcode";
import { useAuth } from "../hooks/useAuth";

// U-04 회원가입. 원본 시안: docs/design/stitch/u_04_login_signup/code.html
// 입력값 규칙은 서버(docs/api.md "입력값 규칙")가 최종으로 검사하고, 틀리면 서버가 보낸 문구를 그대로 보여준다.
// 주소는 카카오 우편번호 서비스로 검색한다. 서비스를 불러오지 못하면 직접 입력할 수 있도록 입력 칸은 열어 둔다.
const inputClass =
  "w-full bg-surface-1 border border-hairline rounded-md px-sm py-sm min-h-11 font-body text-body text-ink placeholder:text-ink-muted focus:border-ink focus:ring-0";
const sideButtonClass =
  "shrink-0 inline-flex items-center justify-center border border-hairline bg-surface-1 font-button text-button text-ink px-md min-h-11 rounded-md hover:bg-surface-2 disabled:opacity-60 disabled:cursor-not-allowed";

type FieldProps = {
  id: string;
  label: string;
  required?: boolean;
  hint?: ReactNode;
  children: ReactNode;
};

function Field({ id, label, required, hint, children }: FieldProps) {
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

/** 중복확인 결과. checkedValue는 "사용 가능"으로 확인된 값이고, 입력이 바뀌면 다시 확인해야 한다. */
type CheckState = {
  checkedValue: string | null;
  message: string;
  tone: "muted" | "success" | "error";
};

const UNCHECKED: CheckState = { checkedValue: null, message: "", tone: "muted" };

const toneClass = {
  muted: "text-ink-muted",
  success: "text-semantic-success",
  error: "text-semantic-error",
};

function CheckHint({ state, fallback }: { state: CheckState; fallback?: string }) {
  const message = state.message || fallback;
  if (!message) return null;
  return (
    <p role={state.tone === "error" ? "alert" : undefined} className={`font-caption text-caption ${toneClass[state.tone]}`}>
      {message}
    </p>
  );
}

const EMPTY_FORM: SignupInput = {
  loginId: "",
  password: "",
  email: "",
  name: "",
  phone: "",
  zipCode: "",
  address: "",
  addressDetail: "",
};

export default function SignupPage() {
  const { member } = useAuth();
  const navigate = useNavigate();

  const [form, setForm] = useState<SignupInput>(EMPTY_FORM);
  const [passwordConfirm, setPasswordConfirm] = useState("");
  const [idCheck, setIdCheck] = useState<CheckState>(UNCHECKED);
  const [emailCheck, setEmailCheck] = useState<CheckState>(UNCHECKED);
  const [checking, setChecking] = useState<"loginId" | "email" | null>(null);
  const [formError, setFormError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [addressSearchOpen, setAddressSearchOpen] = useState(false);
  const addressDetailRef = useRef<HTMLInputElement>(null);

  // 주소 검색 버튼을 누르기 전에 스크립트를 미리 받아 두어 검색 창이 빨리 뜨게 한다.
  // 실패해도 버튼을 누를 때 다시 시도하므로 여기서는 무시한다.
  useEffect(() => {
    loadPostcode().catch(() => {});
  }, []);

  if (member) {
    return <Navigate to="/" replace />;
  }

  /** 주소 검색에서 고른 주소를 채우고, 상세 주소를 바로 입력할 수 있게 커서를 옮긴다. */
  const handleAddressSelect = (data: PostcodeResult) => {
    setForm((prev) => ({ ...prev, zipCode: data.zonecode, address: toAddress(data) }));
    setTimeout(() => addressDetailRef.current?.focus());
  };

  const passwordMismatch = passwordConfirm.length > 0 && form.password !== passwordConfirm;

  /** 입력 칸 하나를 바꾼다. 아이디·이메일이 바뀌면 중복확인을 다시 해야 한다. */
  const update = (key: keyof SignupInput) => (event: { target: { value: string } }) => {
    const value = event.target.value;
    setForm((prev) => ({ ...prev, [key]: value }));
    if (key === "loginId") setIdCheck(UNCHECKED);
    if (key === "email") setEmailCheck(UNCHECKED);
  };

  const checkLoginId = async () => {
    const value = form.loginId.trim();
    if (!value) {
      setIdCheck({ ...UNCHECKED, message: "아이디를 입력해 주세요.", tone: "error" });
      return;
    }
    setChecking("loginId");
    try {
      setIdCheck(
        (await isLoginIdAvailable(value))
          ? { checkedValue: value, message: "사용할 수 있는 아이디예요.", tone: "success" }
          : { ...UNCHECKED, message: "이미 사용 중인 아이디예요.", tone: "error" },
      );
    } catch (e) {
      setIdCheck({ ...UNCHECKED, message: errorMessage(e), tone: "error" });
    } finally {
      setChecking(null);
    }
  };

  const checkEmail = async () => {
    const value = form.email.trim();
    if (!value) {
      setEmailCheck({ ...UNCHECKED, message: "이메일을 입력해 주세요.", tone: "error" });
      return;
    }
    setChecking("email");
    try {
      setEmailCheck(
        (await isEmailAvailable(value))
          ? { checkedValue: value, message: "사용할 수 있는 이메일이에요.", tone: "success" }
          : { ...UNCHECKED, message: "이미 가입된 이메일이에요.", tone: "error" },
      );
    } catch (e) {
      setEmailCheck({ ...UNCHECKED, message: errorMessage(e), tone: "error" });
    } finally {
      setChecking(null);
    }
  };

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFormError("");

    if (form.password !== passwordConfirm) {
      setFormError("비밀번호가 일치하지 않아요.");
      return;
    }
    if (idCheck.checkedValue !== form.loginId.trim()) {
      setFormError("아이디 중복확인을 해 주세요.");
      return;
    }
    if (emailCheck.checkedValue !== form.email.trim()) {
      setFormError("이메일 중복확인을 해 주세요.");
      return;
    }

    setSubmitting(true);
    try {
      await signup(form);
      navigate("/login", { replace: true, state: { notice: "회원가입이 완료됐어요. 로그인해 주세요." } });
    } catch (e) {
      // 중복확인 뒤에 다른 사람이 먼저 가입한 경우
      if (e instanceof ApiError && e.code === "DUPLICATE_LOGIN_ID") {
        setIdCheck({ ...UNCHECKED, message: e.message, tone: "error" });
      }
      if (e instanceof ApiError && e.code === "DUPLICATE_EMAIL") {
        setEmailCheck({ ...UNCHECKED, message: e.message, tone: "error" });
      }
      setFormError(errorMessage(e));
      setSubmitting(false);
    }
  };

  return (
    <main className="flex-1 w-full px-lg py-xxl flex items-start justify-center">
      <section className="w-full max-w-xl bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-xl">
        <div className="flex flex-col gap-xs">
          <span className="font-eyebrow text-eyebrow text-ink-muted">신규 지원자</span>
          <h1 className="font-headline text-headline text-ink">회원가입</h1>
        </div>

        <form onSubmit={handleSubmit} className="flex flex-col gap-xl">
          {/* 1. 계정 정보: 로그인에 쓰는 값 */}
          <section className="flex flex-col gap-md">
            <h2 className="font-card text-card-title text-ink">계정 정보</h2>

            <Field
              id="signup-login-id"
              label="아이디"
              required
              hint={<CheckHint state={idCheck} fallback="영문 소문자, 숫자 4~20자" />}
            >
              <div className="flex gap-xs">
                <input
                  id="signup-login-id"
                  type="text"
                  required
                  autoComplete="username"
                  placeholder="아이디 입력"
                  value={form.loginId}
                  onChange={update("loginId")}
                  className={inputClass}
                />
                <button type="button" onClick={checkLoginId} disabled={checking === "loginId"} className={sideButtonClass}>
                  중복확인
                </button>
              </div>
            </Field>

            <Field
              id="signup-password"
              label="비밀번호"
              required
              hint={<p className="font-caption text-caption text-ink-muted">영문, 숫자를 섞어 8자 이상</p>}
            >
              <input
                id="signup-password"
                type="password"
                required
                autoComplete="new-password"
                placeholder="비밀번호 입력"
                value={form.password}
                onChange={update("password")}
                className={inputClass}
              />
            </Field>

            <Field
              id="signup-password-confirm"
              label="비밀번호 확인"
              required
              hint={
                passwordMismatch && (
                  <p className="font-caption text-caption text-semantic-error">비밀번호가 일치하지 않아요.</p>
                )
              }
            >
              <input
                id="signup-password-confirm"
                type="password"
                required
                autoComplete="new-password"
                placeholder="비밀번호 재입력"
                value={passwordConfirm}
                onChange={(e) => setPasswordConfirm(e.target.value)}
                aria-invalid={passwordMismatch}
                className={`${inputClass} ${passwordMismatch ? "border-semantic-error" : ""}`}
              />
            </Field>
          </section>

          {/* 2. 회원 정보: 연락·안내에 쓰는 값 */}
          <section className="flex flex-col gap-md pt-xl border-t border-hairline-soft">
            <h2 className="font-card text-card-title text-ink">회원 정보</h2>

            <Field id="signup-name" label="이름" required>
              <input
                id="signup-name"
                type="text"
                required
                autoComplete="name"
                placeholder="홍길동"
                value={form.name}
                onChange={update("name")}
                className={inputClass}
              />
            </Field>

            <Field id="signup-email" label="이메일" required hint={<CheckHint state={emailCheck} />}>
              <div className="flex gap-xs">
                <input
                  id="signup-email"
                  type="email"
                  required
                  autoComplete="email"
                  placeholder="name@example.com"
                  value={form.email}
                  onChange={update("email")}
                  className={inputClass}
                />
                <button type="button" onClick={checkEmail} disabled={checking === "email"} className={sideButtonClass}>
                  중복확인
                </button>
              </div>
            </Field>

            <Field id="signup-phone" label="연락처" required>
              <input
                id="signup-phone"
                type="tel"
                required
                autoComplete="tel"
                placeholder="010-1234-5678"
                value={form.phone}
                onChange={update("phone")}
                className={inputClass}
              />
            </Field>

            <Field id="signup-zip-code" label="주소" required>
              <div className="flex flex-col gap-xs">
                <div className="flex gap-xs">
                  <input
                    id="signup-zip-code"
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
          </section>

          {/* 3. 약관 동의와 가입 */}
          <div className="flex flex-col gap-lg pt-xl border-t border-hairline-soft">
            <label className="flex items-start gap-sm cursor-pointer">
              <input type="checkbox" required className="mt-xxs rounded-xs border-hairline text-primary focus:ring-primary" />
              <span className="font-body text-body-sm text-ink-muted">이용약관 및 개인정보 수집·이용에 동의합니다 (필수)</span>
            </label>

            {formError && (
              <p role="alert" className="font-body text-body-sm text-semantic-error">
                {formError}
              </p>
            )}

            <button
              type="submit"
              disabled={submitting}
              className="w-full inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-12 rounded-md hover:opacity-90 disabled:opacity-60 disabled:cursor-not-allowed"
            >
              {submitting ? "가입 중..." : "가입하기"}
            </button>
          </div>
        </form>

        <p className="font-body text-body-sm text-ink-muted text-center pt-md border-t border-hairline-soft">
          이미 계정이 있나요?{" "}
          <Link to="/login" className="text-ink underline underline-offset-4">로그인</Link>
        </p>
      </section>

      {addressSearchOpen && (
        <AddressSearchDialog onSelect={handleAddressSelect} onClose={() => setAddressSearchOpen(false)} />
      )}
    </main>
  );
}
