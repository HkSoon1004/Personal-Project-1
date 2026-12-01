import { Link } from "react-router";

// U-04 로그인. 원본 시안: docs/design/stitch/u_04_login_signup/code.html
const inputClass =
  "bg-surface-1 border border-hairline rounded-md px-sm py-sm min-h-11 font-body text-body text-ink placeholder:text-ink-muted focus:border-ink focus:ring-0";

export default function LoginPage() {
  return (
    <main className="flex-1 w-full px-lg py-xxl flex items-start justify-center">
      <section className="w-full max-w-md bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-lg">
        <div className="flex flex-col gap-xs">
          <span className="font-eyebrow text-eyebrow text-ink-muted">기존 회원</span>
          <h1 className="font-headline text-headline text-ink">로그인</h1>
        </div>

        <form className="flex flex-col gap-md">
          <div className="flex flex-col gap-xs">
            <label htmlFor="login-id" className="font-body text-body-sm text-ink">아이디</label>
            <input id="login-id" type="text" autoComplete="username" placeholder="아이디 입력" className={inputClass} />
          </div>
          <div className="flex flex-col gap-xs">
            <label htmlFor="login-password" className="font-body text-body-sm text-ink">비밀번호</label>
            <input id="login-password" type="password" autoComplete="current-password" placeholder="비밀번호 입력" className={inputClass} />
          </div>
          <button type="submit" className="w-full inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-11 rounded-md hover:opacity-90 mt-xs">
            로그인
          </button>
        </form>

        <p className="font-body text-body-sm text-ink-muted text-center pt-md border-t border-hairline-soft">
          계정이 없나요?{" "}
          <Link to="/signup" className="text-ink underline underline-offset-4">회원가입</Link>
        </p>
      </section>
    </main>
  );
}
