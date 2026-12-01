// Cloudflare Pages Function: 배포 사이트의 /api/** 요청을 Render의 백엔드로 전달한다.
// 개발 중 Vite 프록시(vite.config.ts)와 같은 역할이다. 브라우저는 프론트와 같은 주소로 요청하므로
// 세션 쿠키(SameSite=Lax)가 그대로 오가고 CORS 설정도 필요 없다.
//
// 백엔드 주소는 Cloudflare Pages 설정의 환경 변수 BACKEND_ORIGIN에 넣는다.
// 예: https://careerfit-backend.onrender.com (끝에 / 없이)
//
// 파일 이름의 [[path]]는 /api 아래의 모든 경로(/api/me, /api/auth/login …)를 이 함수가 받는다는 뜻이다.

type Env = {
  BACKEND_ORIGIN?: string;
};

type PagesContext = {
  request: Request;
  env: Env;
};

export async function onRequest({ request, env }: PagesContext): Promise<Response> {
  if (!env.BACKEND_ORIGIN) {
    return Response.json(
      { code: "INTERNAL_ERROR", message: "백엔드 주소(BACKEND_ORIGIN)가 설정되지 않았습니다." },
      { status: 503 },
    );
  }

  const url = new URL(request.url);
  const target = new URL(url.pathname + url.search, env.BACKEND_ORIGIN);
  // 메서드, 헤더(쿠키 포함), 본문을 그대로 담아 백엔드로 보내고, 응답(Set-Cookie 포함)도 그대로 돌려준다.
  return fetch(new Request(target, request));
}
