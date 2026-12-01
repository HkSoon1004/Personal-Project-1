import { createContext, useContext } from "react";
import type { Member } from "../api/auth";

// 로그인 상태를 앱 전체에서 함께 쓴다. 값은 AuthProvider(components/AuthProvider.tsx)가 채운다.

export type AuthState = {
  /** 처음 /api/me로 로그인 상태를 확인하는 중이면 true */
  loading: boolean;
  /** 로그인한 회원. 비로그인이면 null */
  member: Member | null;
  /** 로그인 성공 후 받은 회원 정보를 저장한다. */
  setMember: (member: Member | null) => void;
  /** 서버에 로그아웃을 요청하고 로그인 상태를 지운다. */
  logout: () => Promise<void>;
};

export const AuthContext = createContext<AuthState | null>(null);

export function useAuth(): AuthState {
  const auth = useContext(AuthContext);
  if (!auth) {
    throw new Error("useAuth는 AuthProvider 안에서만 쓸 수 있습니다.");
  }
  return auth;
}
