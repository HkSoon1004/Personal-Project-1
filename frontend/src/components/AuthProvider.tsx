import { useQueryClient } from "@tanstack/react-query";
import { useCallback, useEffect, useMemo, useState, type ReactNode } from "react";
import { fetchMe, logout as requestLogout, type Member } from "../api/auth";
import { AuthContext } from "../hooks/useAuth";

/**
 * 앱이 처음 열릴 때 /api/me로 로그인 상태를 한 번 확인한다.
 * 세션 쿠키는 HttpOnly라서 자바스크립트로 읽을 수 없으므로, 서버에 물어봐야 로그인 여부를 알 수 있다.
 */
export default function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [loading, setLoading] = useState(true);
  const [member, setMember] = useState<Member | null>(null);

  useEffect(() => {
    let ignore = false;
    fetchMe()
      .then((me) => {
        if (!ignore) setMember(me);
      })
      .catch(() => {
        // 서버에 연결할 수 없으면 비로그인으로 보고 화면은 그대로 보여준다.
        if (!ignore) setMember(null);
      })
      .finally(() => {
        if (!ignore) setLoading(false);
      });
    return () => {
      ignore = true;
    };
  }, []);

  /**
   * 로그인한 회원을 바꾼다 (로그인·로그아웃·내 정보 수정).
   * 회원이 바뀌면 이전 회원의 데이터(지원 현황 등, queryKey가 ["me", ...])가 보이면 안 되므로 받아 둔 것을 지운다.
   */
  const changeMember = useCallback(
    (next: Member | null) => {
      queryClient.removeQueries({ queryKey: ["me"] });
      setMember(next);
    },
    [queryClient],
  );

  const logout = useCallback(async () => {
    try {
      await requestLogout();
    } finally {
      // 서버 요청이 실패해도(이미 만료된 세션 등) 화면에서는 로그아웃 상태로 바꾼다.
      changeMember(null);
    }
  }, [changeMember]);

  const value = useMemo(
    () => ({ loading, member, setMember: changeMember, logout }),
    [loading, member, changeMember, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
