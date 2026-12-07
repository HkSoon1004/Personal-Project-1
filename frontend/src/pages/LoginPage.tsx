import { useState, type FormEvent } from "react";
import { Link, Navigate, useLocation, useSearchParams } from "react-router";
import { login } from "../api/auth";
import { errorMessage } from "../api/client";
import { useAuth } from "../hooks/useAuth";

// U-04 로그인. 원본 시안: docs/design/stitch/u_04_login_signup/code.html
const inputClass =
  "bg-surface-1 border border-hairline rounded-md px-sm py-sm min-h-11 font-body text-body text-ink placeholder:text-ink-muted focus:border-ink focus:ring-0";

/** 공개 데모 계정 (백엔드 DemoData.DEMO_LOGIN_ID / DEMO_PASSWORD와 같은 값). 비밀 값이 아니라 일부러 공개하는 값이다. */
const DEMO_LOGIN_ID = "demo";
const DEMO_PASSWORD = "demo1234!";
/** 결제 화면에서 써 볼 수 있는 쿠폰 (백엔드 DemoData.DEMO_COUPON_CODE와 같은 값) */
const DEMO_COUPON_CODE = "WELCOME10";

/** 로그인 후 돌아갈 주소. 다른 사이트로 보내는 주소(//evil.com 등)는 받지 않는다. */
function safeRedirect(value: string | null): string {
  return value && value.startsWith("/") && !value.startsWith("//") ? value : "/";
}

export default function LoginPage() {
  const { member, setMember } = useAuth();
  const [searchParams] = useSearchParams();
  const location = useLocation();
  const redirect = safeRedirect(searchParams.get("redirect"));
  // 회원가입을 마치고 넘어오면 안내 문구를 보여준다.
  const notice = (location.state as { notice?: string } | null)?.notice;

  const [loginId, setLoginId] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  // 이미 로그인한 상태면 원래 가려던 화면으로 보낸다.
  if (member) {
    return <Navigate to={redirect} replace />;
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setError("");
    setSubmitting(true);
    try {
      // 회원 정보가 저장되면 위의 if (member) 분기가 원래 가려던 화면으로 보낸다.
      setMember(await login(loginId, password));
    } catch (e) {
      setError(errorMessage(e));
      setSubmitting(false);
    }
  };

  return (
    <main className="flex-1 w-full px-lg py-xxl flex items-start justify-center">
      <section className="w-full max-w-md bg-surface-1 border border-hairline rounded-xl p-xl flex flex-col gap-lg">
        <div className="flex flex-col gap-xs">
          <span className="font-eyebrow text-eyebrow text-ink-muted">기존 회원</span>
          <h1 className="font-headline text-headline text-ink">로그인</h1>
        </div>

        {notice && (
          <p role="status" className="font-body text-body-sm text-semantic-success">
            {notice}
          </p>
        )}

        <form onSubmit={handleSubmit} className="flex flex-col gap-md">
          <div className="flex flex-col gap-xs">
            <label htmlFor="login-id" className="font-body text-body-sm text-ink">아이디</label>
            <input
              id="login-id"
              type="text"
              required
              autoComplete="username"
              placeholder="아이디 입력"
              value={loginId}
              onChange={(e) => setLoginId(e.target.value)}
              className={inputClass}
            />
          </div>
          <div className="flex flex-col gap-xs">
            <label htmlFor="login-password" className="font-body text-body-sm text-ink">비밀번호</label>
            <input
              id="login-password"
              type="password"
              required
              autoComplete="current-password"
              placeholder="비밀번호 입력"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className={inputClass}
            />
          </div>

          {error && (
            <p role="alert" className="font-body text-body-sm text-semantic-error">
              {error}
            </p>
          )}

          <button
            type="submit"
            disabled={submitting}
            className="w-full inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-11 rounded-md hover:opacity-90 disabled:opacity-60 disabled:cursor-not-allowed mt-xs"
          >
            {submitting ? "로그인 중..." : "로그인"}
          </button>
        </form>

        {/* 둘러보기용 공개 데모 계정. 백엔드 DemoData와 같은 값이고, 서버가 재시작하면 처음 상태로 돌아간다. */}
        <div className="bg-canvas border border-hairline-soft rounded-md p-md flex flex-col gap-xs">
          <p className="font-body text-body-sm text-ink">
            둘러보기용 데모 계정: <strong>{DEMO_LOGIN_ID}</strong> / <strong>{DEMO_PASSWORD}</strong>
          </p>
          <p className="font-body text-body-sm text-ink-muted">
            합격한 지원서가 있어 결제(테스트 결제, 실제 청구 없음)와 환불까지 해볼 수 있어요. 결제 화면에서 쿠폰
            코드 <strong className="text-ink">{DEMO_COUPON_CODE}</strong>(10% 할인)도 써 볼 수 있어요. 데이터는 서버가 다시
            시작되면 처음 상태로 돌아가요.
          </p>
          <button
            type="button"
            onClick={() => {
              setLoginId(DEMO_LOGIN_ID);
              setPassword(DEMO_PASSWORD);
            }}
            className="self-start font-body text-body-sm text-ink underline underline-offset-4"
          >
            데모 계정 입력하기
          </button>
        </div>

        <p className="font-body text-body-sm text-ink-muted text-center pt-md border-t border-hairline-soft">
          계정이 없나요?{" "}
          <Link to="/signup" className="text-ink underline underline-offset-4">회원가입</Link>
        </p>
      </section>
    </main>
  );
}
