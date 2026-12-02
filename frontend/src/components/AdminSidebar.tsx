import { Link, NavLink, useNavigate } from "react-router";
import { useAuth } from "../hooks/useAuth";
import Logo from "./Logo";

// TODO: 지원자 심사 메뉴의 기수 ID(12)는 시안의 예시 값이다. M3(지원과 심사)에서 기수 선택 흐름으로 바꾼다.
const menus = [
  { to: "/admin", label: "대시보드" },
  { to: "/admin/courses", label: "과정 관리" },
  { to: "/admin/cohorts", label: "기수 관리" },
  { to: "/admin/cohorts/12/applications", label: "지원자 심사" },
  { to: "/admin/payments", label: "결제·환불 관리" },
];

const menuClass = ({ isActive }: { isActive: boolean }) =>
  `shrink-0 whitespace-nowrap font-body text-body-sm px-sm py-sm rounded-md ${
    isActive ? "bg-surface-2 text-ink" : "text-ink-muted hover:text-ink hover:bg-canvas"
  }`;

const logoutClass = "font-caption text-caption text-ink-muted hover:text-ink";

// md 이상: 왼쪽 세로 사이드바 / md 미만(모바일): 상단 바 + 가로로 스크롤되는 메뉴
export default function AdminSidebar() {
  const { member, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate("/");
  };

  return (
    <aside className="w-full md:w-60 shrink-0 bg-surface-1 border-b md:border-b-0 md:border-r border-hairline md:min-h-screen flex flex-col md:justify-between p-md md:p-lg">
      <div className="flex flex-col gap-md md:gap-xl">
        <div className="flex items-center justify-between">
          {/* 로고를 누르면 사용자 메인으로 돌아간다. 관리자 첫 화면은 "대시보드" 메뉴로 간다. */}
          <span className="inline-flex items-center gap-xs text-ink">
            <Link to="/" aria-label="커리어핏 메인으로" className="inline-flex text-ink">
              <Logo />
            </Link>
            <span className="font-caption text-caption bg-surface-2 text-ink-muted px-xs py-xxs rounded-xs">
              관리자
            </span>
          </span>
          <button type="button" onClick={handleLogout} className={`md:hidden ${logoutClass}`}>
            로그아웃
          </button>
        </div>
        <nav
          aria-label="관리자 메뉴"
          className="flex md:flex-col gap-xxs overflow-x-auto -mx-md px-md md:mx-0 md:px-0"
        >
          {menus.map((menu) => (
            // end: 하위 경로(/admin/cohorts/12/...)에서 상위 메뉴까지 함께 강조되지 않게 한다
            <NavLink key={menu.to} to={menu.to} end className={menuClass}>
              {menu.label}
            </NavLink>
          ))}
        </nav>
      </div>
      <div className="hidden md:flex pt-md border-t border-hairline-soft items-center justify-between">
        <span className="font-body text-body-sm text-ink">{member?.name ?? "관리자"}</span>
        <button type="button" onClick={handleLogout} className={logoutClass}>
          로그아웃
        </button>
      </div>
    </aside>
  );
}
