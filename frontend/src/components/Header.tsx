import { useState } from "react";
import { Link, NavLink, useNavigate } from "react-router";
import { useAuth } from "../hooks/useAuth";
import { useCourses } from "../hooks/useCourses";
import { activeEarlyBirdPrice, CATEGORY_LABEL, daysUntilRecruitEnd } from "../utils/course";
import Logo from "./Logo";

const menus = [
  { to: "/courses", label: "과정" },
  { to: "/career", label: "취업지원" },
  { to: "/library", label: "도서관" },
  { to: "/naeil-card", label: "내일배움카드", badge: "국비" },
];

const navLinkClass = ({ isActive }: { isActive: boolean }) =>
  `inline-flex items-center gap-xxs font-body text-body-sm px-sm py-xs rounded-md transition-colors duration-state-change ${
    isActive ? "text-ink bg-surface-2" : "text-ink-muted hover:text-ink hover:bg-surface-2"
  }`;

const mobileLinkClass = ({ isActive }: { isActive: boolean }) =>
  `flex items-center justify-between font-body text-body px-sm py-sm rounded-md ${
    isActive ? "bg-surface-2 text-ink" : "text-ink hover:bg-surface-2"
  }`;

const pillLinkClass = ({ isActive }: { isActive: boolean }) =>
  `font-body text-body-sm text-ink px-sm py-xs rounded-md transition-colors duration-state-change ${
    isActive ? "bg-surface-2" : "hover:bg-surface-2"
  }`;

function MenuBadge({ text }: { text: string }) {
  return (
    <span className="font-caption text-caption bg-accent text-on-primary px-xs rounded-pill leading-5">{text}</span>
  );
}

/**
 * 모집 안내 띠. 모집 중인 기수 가운데 마감이 가장 빠른 기수를 실제 데이터로 보여 준다.
 * 과정 목록은 메인·목록 화면과 같은 queryKey(["courses"])라 한 번만 받는다.
 * 불러오는 중이거나 모집 중인 기수가 없으면 과정 목록으로 가는 안내를 보여 줘 띠 높이가 바뀌지 않게 한다.
 */
function RecruitBanner({ onClick }: { onClick: () => void }) {
  const { data: courses } = useCourses();
  const next = courses
    ?.flatMap((course) =>
      course.cohorts
        .filter((cohort) => cohort.status === "RECRUITING" && daysUntilRecruitEnd(cohort) >= 0)
        .map((cohort) => ({ course, cohort })),
    )
    .sort((a, b) => a.cohort.recruitEndAt.localeCompare(b.cohort.recruitEndAt))[0];

  const end = next?.cohort.recruitEndAt;
  return (
    <Link
      to={next ? `/courses/${next.course.id}` : "/courses"}
      onClick={onClick}
      className="block bg-inverse-canvas text-inverse-ink hover:bg-primary transition-colors duration-state-change"
    >
      <div className="max-w-[1280px] mx-auto px-lg h-9 flex items-center justify-center gap-xs font-caption text-caption">
        <span className="w-1.5 h-1.5 rounded-full bg-accent animate-pulse" aria-hidden="true" />
        {next && end ? (
          <span>
            <strong className="font-semibold">
              {CATEGORY_LABEL[next.course.category]} {next.cohort.generation}기
            </strong>{" "}
            모집 중
            <span className="hidden sm:inline">
              {" "}
              · {Number(end.slice(5, 7))}월 {Number(end.slice(8, 10))}일 마감, 남은 자리 {next.cohort.remainingSeats}석
              {activeEarlyBirdPrice(next.cohort) !== null && " · 얼리버드 진행 중"}
            </span>
          </span>
        ) : (
          <span>부트캠프 기수별 모집 일정 보기</span>
        )}
        <span className="material-symbols-outlined text-body-sm" aria-hidden="true">arrow_forward</span>
      </div>
    </Link>
  );
}

export default function Header() {
  const [open, setOpen] = useState(false);
  const close = () => setOpen(false);
  const { loading, member, logout } = useAuth();
  const navigate = useNavigate();
  const loggedIn = member !== null;
  // 관리자는 지원·결제를 하지 않으므로 마이페이지 대신 관리자 화면 링크를 보여 준다.
  const accountLink = member?.role === "ADMIN" ? { to: "/admin", label: "관리자" } : { to: "/my", label: "마이페이지" };

  const handleLogout = async () => {
    close();
    await logout();
    navigate("/");
  };

  return (
    <header className="sticky top-0 z-30">
      <RecruitBanner onClick={close} />

      <div className="bg-canvas/90 backdrop-blur border-b border-hairline-soft">
        <div className="max-w-[1280px] mx-auto px-lg h-16 flex items-center justify-between gap-lg">
          <div className="flex items-center gap-xl">
            <Link
              to="/"
              onClick={close}
              aria-label="커리어핏 홈"
              className="text-ink rounded-xs focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
            >
              <Logo />
            </Link>
            <nav aria-label="주 메뉴" className="hidden md:flex items-center gap-xxs">
              {menus.map((menu) => (
                <NavLink key={menu.to} to={menu.to} className={navLinkClass}>
                  {menu.label}
                  {menu.badge && <MenuBadge text={menu.badge} />}
                </NavLink>
              ))}
            </nav>
          </div>

          <div className="flex items-center gap-sm">
            <a
              href="tel:01084322077"
              className="hidden lg:inline-flex items-center gap-xxs font-caption text-caption text-ink-muted hover:text-ink tabular-nums"
            >
              <span className="material-symbols-outlined text-body-sm" aria-hidden="true">call</span>
              상담 010-8432-2077
            </a>
            {/* 로그인 상태를 확인하는 동안에는 버튼이 바뀌며 깜빡이지 않도록 감춘다 */}
            <div className={`hidden md:flex items-center gap-sm ${loading ? "invisible" : ""}`}>
              {loggedIn ? (
                <>
                  <NavLink to={accountLink.to} className={pillLinkClass}>
                    {accountLink.label}
                  </NavLink>
                  <button
                    type="button"
                    onClick={handleLogout}
                    className="font-body text-body-sm text-ink-muted px-sm py-xs rounded-md hover:text-ink"
                  >
                    로그아웃
                  </button>
                </>
              ) : (
                <>
                  <NavLink to="/login" className={pillLinkClass}>
                    로그인
                  </NavLink>
                  <Link
                    to="/signup"
                    className="inline-flex items-center justify-center bg-primary text-on-primary font-button text-button px-md py-sm min-h-10 rounded-md transition-colors duration-state-change ease-state-change hover:opacity-90 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary focus-visible:ring-offset-2 focus-visible:ring-offset-canvas"
                  >
                    회원가입
                  </Link>
                </>
              )}
            </div>
            {/* 모바일 메뉴 버튼 */}
            <button
              type="button"
              onClick={() => setOpen((v) => !v)}
              aria-expanded={open}
              aria-controls="mobile-menu"
              aria-label={open ? "메뉴 닫기" : "메뉴 열기"}
              className="md:hidden inline-flex items-center justify-center w-10 h-10 rounded-md text-ink hover:bg-surface-2"
            >
              <span className="material-symbols-outlined" aria-hidden="true">{open ? "close" : "menu"}</span>
            </button>
          </div>
        </div>

        {/* 모바일 메뉴 패널 */}
        {open && (
          <div id="mobile-menu" className="md:hidden border-t border-hairline-soft bg-canvas">
            <nav aria-label="모바일 메뉴" className="px-lg py-md flex flex-col gap-xxs">
              {menus.map((menu) => (
                <NavLink key={menu.to} to={menu.to} onClick={close} className={mobileLinkClass}>
                  <span className="inline-flex items-center gap-xs">
                    {menu.label}
                    {menu.badge && <MenuBadge text={menu.badge} />}
                  </span>
                  <span className="material-symbols-outlined text-ink-muted" aria-hidden="true">chevron_right</span>
                </NavLink>
              ))}
              <div className="grid grid-cols-2 gap-xs pt-md mt-xs border-t border-hairline-soft">
                {loggedIn ? (
                  <>
                    <Link to={accountLink.to} onClick={close} className="inline-flex items-center justify-center border border-hairline bg-surface-1 font-button text-button text-ink min-h-10 rounded-md">
                      {accountLink.label}
                    </Link>
                    <button type="button" onClick={handleLogout} className="inline-flex items-center justify-center font-button text-button text-ink-muted min-h-10 rounded-md">
                      로그아웃
                    </button>
                  </>
                ) : (
                  <>
                    <Link to="/login" onClick={close} className="inline-flex items-center justify-center border border-hairline bg-surface-1 font-button text-button text-ink min-h-10 rounded-md">
                      로그인
                    </Link>
                    <Link to="/signup" onClick={close} className="inline-flex items-center justify-center bg-primary text-on-primary font-button text-button min-h-10 rounded-md">
                      회원가입
                    </Link>
                  </>
                )}
              </div>
            </nav>
          </div>
        )}
      </div>
    </header>
  );
}
