import { ApiError, apiFetch } from "./client";

// 회원·인증 API (docs/api.md "회원")

export type Member = {
  id: number;
  loginId: string;
  email: string;
  name: string;
  phone: string;
  zipCode: string;
  address: string;
  addressDetail: string | null;
  role: "USER" | "ADMIN";
};

export type SignupInput = {
  loginId: string;
  password: string;
  email: string;
  name: string;
  phone: string;
  zipCode: string;
  address: string;
  addressDetail: string;
};

type Availability = { available: boolean };

export function signup(input: SignupInput) {
  return apiFetch<Member>("/api/auth/signup", { method: "POST", body: input });
}

export async function isLoginIdAvailable(loginId: string) {
  const result = await apiFetch<Availability>(`/api/auth/check-login-id?loginId=${encodeURIComponent(loginId)}`);
  return result.available;
}

export async function isEmailAvailable(email: string) {
  const result = await apiFetch<Availability>(`/api/auth/check-email?email=${encodeURIComponent(email)}`);
  return result.available;
}

export function login(loginId: string, password: string) {
  return apiFetch<Member>("/api/auth/login", { method: "POST", body: { loginId, password } });
}

export function logout() {
  return apiFetch<void>("/api/auth/logout", { method: "POST" });
}

/** 내 정보 수정에서 바꿀 수 있는 값 (FR-MEM-04). 아이디·이메일·비밀번호는 바꿀 수 없다. */
export type ProfileInput = {
  name: string;
  phone: string;
  zipCode: string;
  address: string;
  addressDetail: string;
};

export function updateMe(input: ProfileInput) {
  return apiFetch<Member>("/api/me", { method: "PATCH", body: input });
}

/** 로그인 상태 확인. 비로그인(401)이면 null을 돌려준다. */
export async function fetchMe(): Promise<Member | null> {
  try {
    return await apiFetch<Member>("/api/me");
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return null;
    }
    throw error;
  }
}
