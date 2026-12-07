import type { ComponentType } from "react";
import type { RouteObject } from "react-router";
import RequireAdmin from "./components/RequireAdmin";
import RequireLogin from "./components/RequireLogin";
import UserLayout from "./layouts/UserLayout";
import ApplyDonePage from "./pages/ApplyDonePage";
import ApplyPage from "./pages/ApplyPage";
import CareerPage from "./pages/CareerPage";
import CourseDetailPage from "./pages/CourseDetailPage";
import CourseListPage from "./pages/CourseListPage";
import HomePage from "./pages/HomePage";
import LibraryPage from "./pages/LibraryPage";
import LoginPage from "./pages/LoginPage";
import MyPage from "./pages/MyPage";
import NaeilCardPage from "./pages/NaeilCardPage";
import NotFoundPage from "./pages/NotFoundPage";
import PaymentPage from "./pages/PaymentPage";
import PaymentResultPage from "./pages/PaymentResultPage";
import SignupPage from "./pages/SignupPage";

/**
 * 관리자 화면은 관리자만 들어오므로 처음 받는 JS 파일에 넣지 않고, 그 경로에 들어갈 때 따로 받는다 (React Router의 lazy).
 * 일반 방문자는 관리자 코드를 내려받지 않아 첫 화면이 가벼워진다.
 */
const lazyPage = (load: () => Promise<{ default: ComponentType }>) => async () => ({
  Component: (await load()).default,
});

// 화면 ID는 docs/REQUIREMENTS.md 7장 화면 목록을 따른다.
// 헤더의 로그인 상태는 /api/me로 확인한 실제 값이다 (components/AuthProvider.tsx).
export const routes: RouteObject[] = [
  {
    element: <UserLayout />,
    children: [
      // 비회원도 보는 화면
      { path: "/", element: <HomePage /> }, // U-01
      { path: "/courses", element: <CourseListPage /> }, // U-02
      { path: "/courses/:courseId", element: <CourseDetailPage /> }, // U-03
      { path: "/login", element: <LoginPage /> }, // U-04
      { path: "/signup", element: <SignupPage /> }, // U-04
      { path: "/career", element: <CareerPage /> }, // U-11
      { path: "/library", element: <LibraryPage /> }, // U-12
      { path: "/naeil-card", element: <NaeilCardPage /> }, // U-13
      {
        // 로그인한 회원 화면: 비로그인이면 로그인 화면으로 보낸다.
        element: <RequireLogin />,
        children: [
          { path: "/cohorts/:cohortId/apply", element: <ApplyPage /> }, // U-05
          { path: "/applications/:applicationId/done", element: <ApplyDonePage /> }, // U-06
          { path: "/my", element: <MyPage /> }, // U-07
          { path: "/applications/:applicationId/pay", element: <PaymentPage /> }, // U-08
          { path: "/payments/success", element: <PaymentResultPage result="success" /> }, // U-09
          { path: "/payments/fail", element: <PaymentResultPage result="fail" /> }, // U-09
        ],
      },
      { path: "*", element: <NotFoundPage /> },
    ],
  },
  {
    // 관리자 화면: 비로그인은 로그인 화면으로, 일반 회원은 안내 화면으로 (components/RequireAdmin.tsx)
    path: "/admin",
    element: <RequireAdmin />,
    children: [
      {
        lazy: lazyPage(() => import("./layouts/AdminLayout")),
        children: [
          { index: true, lazy: lazyPage(() => import("./pages/admin/AdminDashboardPage")) }, // A-01
          { path: "courses", lazy: lazyPage(() => import("./pages/admin/AdminCoursesPage")) }, // A-02
          { path: "cohorts", lazy: lazyPage(() => import("./pages/admin/AdminCohortsPage")) }, // A-03
          {
            // A-04 사이드바 입구: 모집 중인 기수로 보낸다
            path: "applications",
            lazy: async () => ({ Component: (await import("./pages/admin/AdminApplicationsPage")).AdminApplicationsEntry }),
          },
          { path: "cohorts/:cohortId/applications", lazy: lazyPage(() => import("./pages/admin/AdminApplicationsPage")) }, // A-04
          { path: "payments", lazy: lazyPage(() => import("./pages/admin/AdminPaymentsPage")) }, // A-05
          { path: "coupons", lazy: lazyPage(() => import("./pages/admin/AdminCouponsPage")) }, // A-06
        ],
      },
    ],
  },
];
