import { Outlet, ScrollRestoration } from "react-router";
import Footer from "../components/Footer";
import Header from "../components/Header";

type UserLayoutProps = {
  /** 인증 API 연동 전까지는 라우트 그룹별로 로그인 상태를 고정한다. */
  loggedIn: boolean;
};

export default function UserLayout({ loggedIn }: UserLayoutProps) {
  return (
    <div className="min-h-screen flex flex-col">
      <Header loggedIn={loggedIn} />
      <Outlet />
      <Footer />
      {/* 새 페이지로 이동하면 맨 위에서 시작하고, 뒤로 가기 하면 이전 스크롤 위치로 돌아간다 */}
      <ScrollRestoration />
    </div>
  );
}
