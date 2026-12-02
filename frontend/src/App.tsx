import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { createBrowserRouter, RouterProvider } from "react-router";
import { ApiError } from "./api/client";
import AuthProvider from "./components/AuthProvider";
import { routes } from "./routes";

const router = createBrowserRouter(routes);

// 서버 데이터(과정 목록 등)를 받아 두고 화면끼리 함께 쓰는 저장소
const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // 1분 동안은 받아 둔 데이터를 그대로 쓰고 다시 요청하지 않는다.
      staleTime: 60_000,
      // 404처럼 다시 보내도 결과가 같은 오류(4xx)는 재시도하지 않는다. 네트워크·서버 오류는 2번까지 다시 시도한다.
      retry: (failureCount, error) => {
        if (error instanceof ApiError && error.status >= 400 && error.status < 500) return false;
        return failureCount < 2;
      },
    },
  },
});

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <RouterProvider router={router} />
      </AuthProvider>
    </QueryClientProvider>
  );
}
