// 백엔드 API 호출 도우미. 응답 형식과 에러 코드는 docs/api.md를 따른다.

/** 백엔드가 { code, message }로 보낸 에러. 서버에 닿지 못한 경우는 code가 NETWORK_ERROR다. */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

const NETWORK_ERROR_MESSAGE = "서버에 연결할 수 없어요. 잠시 후 다시 시도해 주세요.";

type RequestOptions = {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
};

export async function apiFetch<T>(path: string, { method = "GET", body }: RequestOptions = {}): Promise<T> {
  let response: Response;
  try {
    response = await fetch(path, {
      method,
      // 세션 쿠키를 함께 보내고 받는다.
      credentials: "include",
      // 상태를 바꾸는 요청은 백엔드가 application/json만 받는다 (본문이 없는 로그아웃도 마찬가지).
      headers: method === "GET" ? undefined : { "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, "NETWORK_ERROR", NETWORK_ERROR_MESSAGE);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  // 백엔드가 아닌 곳(예: 정적 호스팅의 index.html)이 응답하면 JSON이 아니다.
  const isJson = response.headers.get("Content-Type")?.includes("application/json") ?? false;
  if (!isJson) {
    throw new ApiError(response.status, "NETWORK_ERROR", NETWORK_ERROR_MESSAGE);
  }

  const data = await response.json();
  if (!response.ok) {
    throw new ApiError(response.status, data.code ?? "INTERNAL_ERROR", data.message ?? "요청을 처리하지 못했어요.");
  }
  return data as T;
}

/** 화면에 보여줄 에러 문구 */
export function errorMessage(error: unknown): string {
  return error instanceof ApiError ? error.message : "알 수 없는 오류가 발생했어요.";
}
