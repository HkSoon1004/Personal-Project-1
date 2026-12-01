import { Outlet, ScrollRestoration } from "react-router";
import Footer from "../components/Footer";
import Header from "../components/Header";

export default function UserLayout() {
  return (
    <div className="min-h-screen flex flex-col">
      <Header />
      <Outlet />
      <Footer />
      {/* 새 페이지로 이동하면 맨 위에서 시작하고, 뒤로 가기 하면 이전 스크롤 위치로 돌아간다 */}
      <ScrollRestoration />
    </div>
  );
}
