import { Navigate, Outlet, useLocation } from "react-router";
import { useAuth } from "../hooks/useAuth";

/**
 * 로그인한 회원만 볼 수 있는 화면을 감싼다.
 * 비로그인이면 로그인 화면으로 보내고, 로그인 후 원래 화면으로 돌아오도록 주소를 넘긴다.
 */
export default function RequireLogin() {
  const { loading, member } = useAuth();
  const location = useLocation();

  if (loading) {
    return <main className="flex-1" aria-busy="true" />;
  }
  if (!member) {
    const redirect = encodeURIComponent(location.pathname + location.search);
    return <Navigate to={`/login?redirect=${redirect}`} replace />;
  }
  return <Outlet />;
}
