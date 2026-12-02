import { Link, Navigate, Outlet, useLocation } from "react-router";
import { useAuth } from "../hooks/useAuth";

/**
 * 관리자 화면(/admin/**)을 감싼다.
 * 비로그인이면 로그인 화면으로 보내고(로그인 후 돌아옴), 일반 회원이면 안내만 보여 준다.
 * 화면을 숨기는 것은 편의일 뿐이고, 실제 보호는 백엔드가 /api/admin/** 에서 403으로 막는다.
 */
export default function RequireAdmin() {
  const { loading, member } = useAuth();
  const location = useLocation();

  if (loading) {
    return <main className="min-h-screen bg-canvas" aria-busy="true" />;
  }
  if (!member) {
    const redirect = encodeURIComponent(location.pathname + location.search);
    return <Navigate to={`/login?redirect=${redirect}`} replace />;
  }
  if (member.role !== "ADMIN") {
    return (
      <main className="min-h-screen bg-canvas max-w-[640px] mx-auto px-lg py-section flex flex-col items-start gap-md">
        <h1 className="font-headline text-headline text-ink">관리자만 볼 수 있는 화면이에요</h1>
        <p className="font-body text-body text-ink-muted">관리자 계정으로 다시 로그인해 주세요.</p>
        <Link
          to="/"
          className="inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md hover:opacity-90"
        >
          메인으로
        </Link>
      </main>
    );
  }
  return <Outlet />;
}
