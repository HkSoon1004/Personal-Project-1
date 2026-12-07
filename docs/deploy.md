# 배포

- 프론트: https://careerfit-49z.pages.dev
- 백엔드: https://careerfit-backend-kqt2.onrender.com (직접 접속할 일은 없다. 상태 확인은 `/api/health`)

```
브라우저 ──▶ Cloudflare Pages (careerfit-49z.pages.dev)
              ├─ /api/**  ──▶ Pages Function(frontend/functions/api/[[path]].ts) ──▶ Render 백엔드 (Docker)
              └─ 나머지    ──▶ 프론트 정적 파일 (frontend/dist)
```

- 브라우저는 항상 `pages.dev` 주소 하나와만 통신한다. 그래서 세션 쿠키(SameSite=Lax)가 그대로 오가고 CORS 설정이 필요 없다.
- `main`에 push하면 두 곳이 각각 자동 배포한다.
  - Cloudflare Pages: 프론트 빌드 (설정은 아래 "프론트엔드")
  - Render: GitHub Actions(`backend-ci`) 테스트가 통과하면 `backend/Dockerfile`로 이미지를 만들어 실행

## 백엔드 (Render)

### 처음 한 번 설정

1. https://render.com 에 GitHub 계정으로 가입한다. (무료 Web Service는 카드 등록 없이 쓸 수 있다)
2. **New → Web Service** → GitHub 저장소 연결 → `Personal-Project-1` 선택
3. 설정값

   | 항목 | 값 |
   | --- | --- |
   | Name | `careerfit-backend` (주소가 `https://careerfit-backend.onrender.com`이 된다. 이미 쓰이면 뒤에 글자가 붙는다) |
   | Language | Docker |
   | Branch | `main` |
   | Region | Singapore (한국과 가장 가깝다) |
   | Root Directory | `backend` |
   | Dockerfile Path | `./Dockerfile` (Root Directory 기준) |
   | Instance Type | Free |
   | Environment Variables | `COOKIE_SECURE` = `true` |
   | Health Check Path | `/api/health` (Advanced) |
   | Auto-Deploy | After CI Checks Pass |

4. 배포가 끝나면 `https://<서비스 주소>/api/health`가 `{"status":"ok"}`를 돌려주는지 확인한다.

### 환경 변수

| 이름 | 값 | 설명 |
| --- | --- | --- |
| `PORT` | (Render가 자동으로 넣음) | 서버가 이 포트로 뜬다 |
| `COOKIE_SECURE` | `true` | 세션 쿠키를 HTTPS에서만 보낸다 |
| `ADMIN_LOGIN_ID` | 관리자 아이디 (영문 소문자·숫자 4~20자) | 서버 시작 시 이 아이디로 관리자 계정을 만든다 |
| `ADMIN_PASSWORD` | **추측하기 어려운 긴 비밀번호** | 로컬용 비밀번호를 그대로 쓰지 않는다. 누구나 배포 주소에서 로그인을 시도할 수 있다 |
| `TOSS_SECRET_KEY` | 토스페이먼츠 **시크릿 키** (`test_gsk_...`) | 결제 승인·취소 API 호출용. 백엔드에만 넣는다 |
| `DEMO_DATA` | (넣지 않음) | 기본값 `true`: 서버가 뜰 때 시연용 데이터를 넣는다. 넣고 싶지 않을 때만 `false` |

DB를 붙이면 DB 주소·비밀번호를 여기에 추가한다. 비밀 값은 코드나 저장소에 넣지 않는다.

- `ADMIN_LOGIN_ID`와 `ADMIN_PASSWORD`는 둘 다 넣거나 둘 다 비운다. 하나만 있으면 서버가 시작하지 않는다.
  비밀번호가 회원가입 규칙(영문과 숫자를 섞어 8~64자)에 맞지 않아도 서버가 시작하지 않는다.
- 지금은 메모리 저장소라 서버가 재시작할 때마다 관리자 계정을 새로 만든다. 비밀번호를 바꾸려면 Render 환경 변수를 고치고 재배포한다.

### 로컬 환경 변수 (`.env`)

로컬에서는 저장소 루트의 `.env`에 값을 적고 `./gradlew run`으로 실행하면 서버에 환경 변수로 넘어간다 (`backend/build.gradle.kts`).
`.env`는 `.gitignore`에 있어 커밋되지 않는다. 처음에는 `.env.example`을 복사해 만든다.

```bash
cp .env.example .env   # 그다음 값을 채운다
```

IntelliJ에서 `Application.main`을 직접 실행하면 `.env`를 읽지 않으므로 실행 설정의 Environment variables에 따로 넣는다.

### 무료 요금제에서 알아둘 점

- 15분 동안 요청이 없으면 서버가 잠든다. 다음 첫 요청은 깨어나는 데 1분 가까이 걸릴 수 있다.
- 메모리 저장소라서 서버가 재시작·재배포되거나 잠들면 회원, 세션, 지원서, 결제 기록이 모두 사라진다.
  이번 프로젝트는 DB 없이 마무리하므로(2026-12-04 결정), 서버가 뜰 때마다 시연용 데이터(`backend/.../DemoData.java`)를 다시 넣는다.
  - 공개 데모 계정 `demo` / `demo1234!` (로그인 화면에 안내): 합격·심사중·불합격 지원서가 있어 바로 결제와 환불을 해볼 수 있다
  - 쿠폰 4개: 결제 화면에서 써 볼 수 있는 `WELCOME10`(10%, 로그인 화면에 안내)·`CAREER300K`(30만원)와 관리자 화면 상태 시연용(기간 만료, 사용 중지). 얼리버드는 `SampleData`의 백엔드 12·13기에 있다
  - 데모 회원 6명 (로그인 불가): 관리자 심사·결제 현황·대시보드를 채운다. 결제 키가 가짜(`demo_...`)라 `DemoPaymentGateway`가 토스를 부르지 않고 환불 성공으로 처리한다
  - 폐강 시연: 서버가 뜨고 5초 뒤 폐강 배치가 PM 5기(확정 3명 < 최소 8명)를 폐강하고 전액 환불한다. 공개 데모 계정도 그중 한 명이다
  - 환불 재시도 시연: 자동 재시도 3번이 모두 실패한 환불 1건이 관리자 결제·환불 현황에 "처리 필요"로 보인다. "다시 시도"를 누르면 성공한다
  - 토스 테스트 결제 기록은 토스 쪽에는 남지만 우리 서버에서는 사라진다
- 메모리 512MB. JVM이 그 안에서 돌도록 Dockerfile의 `JAVA_OPTS`에서 제한한다.

## 프론트엔드 (Cloudflare Pages)

| 항목 | 값 |
| --- | --- |
| Root directory | `frontend` |
| Build command | `npm run build` |
| Build output | `dist` |
| 환경 변수 | `NODE_VERSION` = `22`, `BACKEND_ORIGIN` = Render 백엔드 주소 (예: `https://careerfit-backend.onrender.com`, 끝에 `/` 없이) |

- `VITE_TOSS_CLIENT_KEY` = 토스페이먼츠 **클라이언트 키** (`test_gck_...`). 결제창을 띄울 때 쓴다.
  빌드할 때 화면 코드에 들어가므로(공개되는 키) 바꾼 뒤에는 다시 배포해야 반영된다. 로컬은 `frontend/.env`에 넣는다 (양식: `frontend/.env.example`).
- `BACKEND_ORIGIN`은 Pages Function이 읽는다. 바꾼 뒤에는 다시 배포해야 반영된다.
- `BACKEND_ORIGIN`이 없으면 `/api/**`는 `503`과 안내 문구를 돌려준다.

## 로컬에서 같은 구성으로 실행

```bash
cd backend && ./gradlew run      # 8080
cd frontend && npm run dev       # 5173, /api는 Vite 프록시가 8080으로 넘긴다
```
