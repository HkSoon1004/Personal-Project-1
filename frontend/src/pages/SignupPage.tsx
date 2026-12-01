import { useState, type ReactNode } from "react";
import { Link } from "react-router";

// U-04 회원가입. 원본 시안: docs/design/stitch/u_04_login_signup/code.html
// 아이디·이메일 중복확인과 주소 검색은 백엔드 API 연동 전이라 아직 실제로 확인하지 않는다.
const inputClass =
  "w-full bg-surface-1 border border-hairline rounded-md px-sm py-sm min-h-11 font-body text-body text-ink placeholder:text-ink-muted focus:border-ink focus:ring-0";
const sideButtonClass =
  "shrink-0 inline-flex items-center justify-center border border-hairline bg-surface-1 font-button text-button text-ink px-md min-h-11 rounded-md hover:bg-surface-2";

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

const PENDING_CHECK_MESSAGE = "중복확인은 서버 연동 후 사용할 수 있어요.";

export default function SignupPage() {
  const [password, setPassword] = useState("");
  const [passwordConfirm, setPasswordConfirm] = useState("");
  const [idCheckMessage, setIdCheckMessage] = useState("");
  const [emailCheckMessage, setEmailCheckMessage] = useState("");

  const passwordMismatch = passwordConfirm.length > 0 && password !== passwordConfirm;

  return (
    <main className="flex-1 w-full px-lg py-xxl flex items-start justify-center">
      <section className="w-full max-w-xl bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-xl">
        <div className="flex flex-col gap-xs">
          <span className="font-eyebrow text-eyebrow text-ink-muted">신규 지원자</span>
          <h1 className="font-headline text-headline text-ink">회원가입</h1>
        </div>

        <form className="flex flex-col gap-xl">
          {/* 1. 계정 정보: 로그인에 쓰는 값 */}
          <section className="flex flex-col gap-md">
            <h2 className="font-card text-card-title text-ink">계정 정보</h2>

            <Field
              id="signup-login-id"
              label="아이디"
              required
              hint={
                <p className="font-caption text-caption text-ink-muted">
                  {idCheckMessage || "영문 소문자, 숫자 4~20자"}
                </p>
              }
            >
              <div className="flex gap-xs">
                <input id="signup-login-id" type="text" required autoComplete="username" placeholder="아이디 입력" className={inputClass} />
                <button type="button" onClick={() => setIdCheckMessage(PENDING_CHECK_MESSAGE)} className={sideButtonClass}>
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
                value={password}
                onChange={(e) => setPassword(e.target.value)}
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
              <input id="signup-name" type="text" required autoComplete="name" placeholder="홍길동" className={inputClass} />
            </Field>

            <Field
              id="signup-email"
              label="이메일"
              required
              hint={emailCheckMessage && <p className="font-caption text-caption text-ink-muted">{emailCheckMessage}</p>}
            >
              <div className="flex gap-xs">
                <input id="signup-email" type="email" required autoComplete="email" placeholder="name@example.com" className={inputClass} />
                <button type="button" onClick={() => setEmailCheckMessage(PENDING_CHECK_MESSAGE)} className={sideButtonClass}>
                  중복확인
                </button>
              </div>
            </Field>

            <Field id="signup-phone" label="연락처" required>
              <input id="signup-phone" type="tel" required autoComplete="tel" placeholder="010-1234-5678" className={inputClass} />
            </Field>

            <Field id="signup-zip-code" label="주소" required>
              <div className="flex flex-col gap-xs">
                <div className="flex gap-xs">
                  <input id="signup-zip-code" type="text" required autoComplete="postal-code" placeholder="우편번호" className={`${inputClass} sm:max-w-40`} />
                  <button type="button" className={sideButtonClass}>
                    주소 검색
                  </button>
                </div>
                <input type="text" required autoComplete="address-line1" aria-label="기본 주소" placeholder="기본 주소" className={inputClass} />
                <input type="text" autoComplete="address-line2" aria-label="상세 주소" placeholder="상세 주소 (선택)" className={inputClass} />
              </div>
            </Field>
          </section>

          {/* 3. 약관 동의와 가입 */}
          <div className="flex flex-col gap-lg pt-xl border-t border-hairline-soft">
            <label className="flex items-start gap-sm cursor-pointer">
              <input type="checkbox" required className="mt-xxs rounded-xs border-hairline text-primary focus:ring-primary" />
              <span className="font-body text-body-sm text-ink-muted">이용약관 및 개인정보 수집·이용에 동의합니다 (필수)</span>
            </label>
            <button type="submit" className="w-full inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-12 rounded-md hover:opacity-90">
              가입하기
            </button>
          </div>
        </form>

        <p className="font-body text-body-sm text-ink-muted text-center pt-md border-t border-hairline-soft">
          이미 계정이 있나요?{" "}
          <Link to="/login" className="text-ink underline underline-offset-4">로그인</Link>
        </p>
      </section>
    </main>
  );
}
