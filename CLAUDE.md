# CLAUDE.md

이 파일은 이 저장소에서 작업하는 Claude(및 AI 코딩 도구)를 위한 프로젝트 안내서다.
상세 요구사항은 `docs/REQUIREMENTS.md`를 기준으로 하며, 이 파일과 충돌하면 요구사항 문서를 따른다.

## 프로젝트 개요

한 교육사가 운영하는 여러 부트캠프 과정(백엔드, 프론트엔드, UI/UX 디자인, PM)을 소개하고,
**지원 → 심사 → 결제 → 수강 확정 → 환불**까지 처리하는 교육 커머스 플랫폼이다.
개인 프로젝트로, 기획부터 프론트엔드·백엔드·배포까지 혼자 진행한다.

- 판매 단위는 **기수(cohort)**다. 과정(course)은 상품의 정체성, 기수는 실제로 정원이 차고 결제되는 단위다.
- 장바구니는 없다. **지원서(application)가 주문 역할**을 하며, 결제는 지원서 단위로 1건이다.

## 기술 스택

| 영역 | 스택 |
| --- | --- |
| 백엔드 | Java 21, Gradle, **Spring 미사용**: JDK 내장 HttpServer + 가상 스레드, Jackson, 세션(DB 저장) 인증, BCrypt, SLF4J + Logback. 상세는 `docs/backend-design.md` |
| DB | **이번 프로젝트는 DB 없이 메모리 저장소로 마무리 (2026-12-04 결정)**. DB를 붙일 때: MySQL 8, JDBC 직접 사용(ORM 없음), HikariCP, Flyway (테스트: Testcontainers). 상세는 `docs/db-design.md` |
| 캐시·락 | Redis (2차부터) |
| 프론트엔드 | React 19, Vite, TypeScript, React Router, Tailwind CSS v3 (디자인 토큰은 Stitch 시안에서 가져옴), TanStack Query (API 연동 시 추가) |
| 결제 | PG사 테스트 모드 (예: 토스페이먼츠) |
| 배포 | 프론트엔드: **Cloudflare Pages** (GitHub `main` push 시 자동 배포, Root Directory `frontend`, 출력 `dist`. 2026-11-30 Vercel 계정 정지로 변경, `frontend/vercel.json`은 Vercel 복귀 대비용) / 백엔드: **Render** (Docker, 2026-12-01 결정), 운영 DB는 외부 MySQL 서비스(미정) |
| 문서·테스트 | API 명세는 `docs/api.md`에 직접 작성, JUnit 5, AssertJ, Testcontainers, k6 |

## 저장소 구조 (예정)

```
/
├── CLAUDE.md
├── docs/
│   ├── REQUIREMENTS.md      # 요구사항 명세 (기준 문서)
│   ├── backend-design.md    # 백엔드 기술 선택, 요청 흐름, 세션 인증, 패키지 구조
│   ├── conventions.md       # 코딩 컨벤션·테스트 원칙
│   ├── db-design.md         # DB 구성, 스키마·JDBC 규칙, 결제·정원 처리 규칙
│   ├── erd.md               # ERD (테이블·컬럼·제약 상세)
│   ├── api.md               # API 명세 (요청·응답 예시)
│   ├── db-migration-guide.md # 메모리 저장소 → MySQL 단계별 안내서
│   ├── deploy.md            # 배포 구성 (Render, Cloudflare Pages, 환경 변수)
│   └── design/stitch/       # Stitch 화면 시안 원본 (화면별 code.html + 디자인 시스템 문서)
├── db/                      # SQL 파일
│   └── migration/           # Flyway 마이그레이션 (V1__xxx.sql)
├── backend/                 # Java 백엔드 (Spring 없음)
│   └── src/main/java/.../
│       ├── Application.java # main: 설정 → 객체 연결(생성자 주입) → 서버 시작
│       ├── global/          # config, http(라우터·필터·예외 처리), json, db(트랜잭션), auth(세션), error, time
│       ├── member/
│       ├── course/
│       ├── cohort/
│       ├── application/
│       ├── payment/
│       ├── refund/
│       ├── coupon/          # 2차 쿠폰 (A-06)
│       └── dashboard/       # 관리자 대시보드 (A-01)
└── frontend/                # React + Vite + TypeScript + Tailwind
    ├── tailwind.config.js   # 디자인 토큰 (Stitch 시안 기준)
    └── src/
        ├── routes.tsx       # 경로 ↔ 화면 매핑 (U-xx, A-xx)
        ├── layouts/         # UserLayout(헤더·푸터), AdminLayout(사이드바)
        ├── pages/           # 화면 단위 (U-xx), pages/admin/ (A-xx)
        ├── components/      # 공통 컴포넌트
        ├── api/             # API 호출 함수 (예정)
        └── hooks/           # (예정)
```


## 자주 쓰는 명령어

```bash
# 백엔드
cd backend && ./gradlew run          # 서버 실행 (application 플러그인)
cd backend && ./gradlew test
cd backend && ./gradlew installDist  # 배포용 실행 묶음 생성

# 프론트엔드
cd frontend && npm install
cd frontend && npm run dev
cd frontend && npm run build

# 로컬 인프라 (MySQL, Redis): DB를 붙일 때 docker-compose.yml을 추가한다. 지금은 없다
# docker compose up -d
```

## 반드시 지킬 도메인 규칙

1. **지원서 상태 전이**는 도메인 객체의 메서드로만 바꾼다. 허용되지 않은 전이는 예외를 던진다.
   - `SUBMITTED → ACCEPTED | REJECTED | CANCELED`
   - `ACCEPTED → CONFIRMED | EXPIRED`
   - `CONFIRMED → REFUNDED | COMPLETED`
   - `CANCELED, REJECTED, EXPIRED, REFUNDED`는 종료 상태다.
2. **같은 회원은 같은 기수에 한 번만 지원**한다. `(member_id, cohort_id)` 유니크 제약.
3. **정원 선점은 결제 시작 시점**에 한다. 선점은 10분 유지, 승인 시 확정, 실패·만료 시 반환한다.
   - 1차 구현: 원자적 UPDATE
     `UPDATE cohort SET reserved_count = reserved_count + 1 WHERE id = ? AND reserved_count < capacity`
   - 영향받은 행이 0이면 `COHORT_FULL` 예외.
4. **결제 승인 전 서버에서 금액을 검증**한다. 클라이언트가 보낸 금액이 저장된 금액과 다르면 승인하지 않는다.
5. **결제 승인은 멱등**해야 한다. `order_id` 유니크 + 상태 검사로 중복 승인을 막는다.
   PG 승인 성공 후 DB 처리가 실패하면 결제 취소(보상 처리)를 한다.
6. **환불액 계산은 `RefundPolicy`로 분리**하고 경계값 테스트를 반드시 작성한다.
7. 금액은 원 단위 정수(`Long`), 시간은 `Asia/Seoul` 기준으로 통일한다.

## 코딩 컨벤션·테스트 원칙

코딩 컨벤션과 테스트 원칙은 `docs/conventions.md`에 있다. 아래 줄로 이 파일과 함께 자동으로 불러온다.

@docs/conventions.md

## 하지 말 것

- PG 시크릿 키, DB 비밀번호 같은 비밀 값을 코드나 저장소에 넣지 않는다. 환경 변수와 GitHub Secrets를 쓴다.
- `docs/REQUIREMENTS.md`의 단계(1차/2차/3차)를 건너뛰어 2차 기능을 먼저 만들지 않는다.
- 요청받지 않은 대규모 리팩터링이나 라이브러리 추가를 하지 않는다. 필요하면 먼저 제안한다.

## 현재 진행 단계

> **작업 순서 조정 (2026-11-30):** DB는 수업에서 DB를 배운 뒤 구축한다. 그 전까지는
> ① 프론트엔드 배포(Cloudflare Pages) → ② 페이지 디자인 수정 + 백엔드 API 구성(DB 없이, 저장소는 인터페이스 + 메모리 구현)
> 순서로 진행하고, DB를 붙일 때 저장소 구현을 JDBC로 바꾼다.
>
> **추가 결정 (2026-12-04):** DB 수업까지 기간이 길어 이번 프로젝트는 **끝까지 DB 없이** 진행한다.
> 서버가 재시작하면 데이터가 사라지므로 서버가 뜰 때마다 시연용 데이터(`DemoData`, 공개 데모 계정 `demo`)를 넣는다.
> DB가 있어야 의미 있는 2차 기능(FR-EXT-05 Redis·k6 비교)은 DB를 붙일 때 한다.
>
> **마무리 결정 (2026-12-07):** 일정상 2차는 얼리버드·쿠폰까지만 하고, 실제 메일 발송과 모집 오픈 사전 알림(FR-NTF-02)은 하지 않는다.
> 문서 정리와 최종 점검으로 이번 프로젝트를 마무리하고, DB 수업 뒤에 이 프로젝트를 다시 구체화한다.

- [x] 프론트엔드 Cloudflare Pages 배포 (정적 페이지, 2026-11-30, https://careerfit-49z.pages.dev)
- [ ] M0. 기획과 시안 (화면 설계서, Stitch 시안, ERD 확정)
  - [x] 1차 ERD 확정 (2026-11-24, `docs/erd.md`, 결제·정원 처리 규칙은 `docs/db-design.md` 8장)
  - [x] Stitch 시안 14개 화면을 React 정적 페이지로 옮김 (2026-11-24, 데이터는 시안의 예시 값 그대로)
  - [x] 백엔드 기술 결정 (2026-11-24, `docs/backend-design.md`)
- [x] M1. 뼈대와 배포 파이프라인 (회원가입·로그인, Docker, GitHub Actions) (2026-12-01, 배포 주소에서 로그인 동작 확인)
  - [x] 백엔드 뼈대 + 회원가입·중복확인·로그인·로그아웃·내 정보 API (2026-12-01, 메모리 저장소, 명세는 `docs/api.md`)
  - [x] 프론트 로그인·회원가입 화면을 API와 연결 (2026-12-01, Vite 프록시, 로그인 상태는 `/api/me`로 확인, 회원 화면은 `RequireLogin`으로 보호)
  - [x] 내 정보 수정 FR-MEM-04 `PATCH /api/me` + 마이페이지 "내 정보" 영역 (2026-12-02, 이름·연락처·주소만, 입력 칸은 `components/FormField.tsx`로 회원가입과 공유)
  - [x] Docker 이미지 + Render 배포 + Cloudflare에서 `/api` 프록시 (2026-12-01, 백엔드 https://careerfit-backend-kqt2.onrender.com, 절차는 `docs/deploy.md`)
- [x] M2. 과정과 기수 (2026-12-02, 배포 사이트에서 관리자가 등록한 기수가 과정 상세에 노출되는 것 확인)
  - [x] 과정·기수 조회 API `GET /api/courses`, `/api/courses/{id}` (2026-12-02, 메모리 저장소 + 시작 데이터 `SampleData`. 상세 내용은 항목별 JSON으로 결정, `docs/erd.md`)
  - [x] 프론트 메인·목록·상세를 API와 연결 (2026-12-02, TanStack Query 추가, 경로 `/courses/{과정 id}`, 분야 탭은 `?category=BACKEND`, 정적 데이터 `src/data/courses.ts` 삭제)
  - [x] 관리자 계정을 환경 변수(`ADMIN_LOGIN_ID`, `ADMIN_PASSWORD`)로 생성 (2026-12-02, 로컬은 `.env`, 배포는 Render Environment)
  - [x] 관리자 과정·기수 목록·등록·수정·상태 변경 API (2026-12-02, 명세는 `docs/api.md`, 기수 상태는 한 단계씩 앞으로만)
  - [x] 관리자 화면 A-02·A-03을 API와 연결 + `/admin` 경로를 관리자만 들어오게 보호 (2026-12-02, `RequireAdmin`, 공통 폼 `components/AdminForm.tsx`)
- [x] M3. 지원과 심사 (2026-12-02, 배포 사이트에서 지원 → 합격 확인. 안내 메일은 M4까지 로그로 대신, 심사는 한 명씩)
  - [x] 지원서 상태 머신(`ApplicationStatus`) + 제출·취소·내 지원 현황 API (2026-12-02, 도메인 클래스는 `CohortApplication`, 모집 여부는 기수 상태로만 판단, 명세는 `docs/api.md` "지원서")
  - [x] 프론트 U-05 지원서 작성 → U-06 지원 완료 → U-07 지원 현황·취소 연결 (2026-12-02, 회원별 데이터는 queryKey `["me", ...]`, 로그아웃·회원 변경 시 지움)
  - [x] 관리자 지원자 목록·합격/불합격 API + A-04 화면 + 사이드바 링크 수정 (2026-12-02, 안내 메일은 `Mailer` 인터페이스 + `LoggingMailer`, 사이드바는 `/admin/applications` → 모집 중인 기수로 이동, A-03에 "지원자" 링크)
  - [x] 배포 사이트에서 지원 → 합격 확인 (2026-12-02)
- [x] M4. 결제와 환불 (2026-12-04, 배포 사이트에서 지원부터 환불까지 확인. 실제 메일 발송만 보류)
  - [x] 결정: 결제 기한 72시간, 선점 10분, 선점은 결제 시작 시, 환불 비율은 REQUIREMENTS 6장 그대로 (2026-12-03). 토스는 문서용 테스트 키(`TOSS_SECRET_KEY`, `VITE_TOSS_CLIENT_KEY`)
  - [x] 결제 준비(정원 선점)·승인 API (2026-12-03, `payment` 패키지. PG는 `PaymentGateway` 인터페이스 + `TossPaymentGateway`(JDK HttpClient), 지원서 단위 잠금, 금액 검증·멱등·보상 취소, 명세는 `docs/api.md` "결제")
  - [x] 프론트 U-08 결제 → U-09 결과 (2026-12-03, `@tosspayments/tosspayments-sdk` 결제위젯, 성공 화면에서 승인 API 호출. 배포 사이트에서 결제·수강 확정 확인, 과정 상세는 내 지원 상태에 맞는 버튼 표시)
  - [x] 스케줄러: 선점 10분 만료, 결제 기한 만료, 기한 24시간 전 메일 (2026-12-03, 1분마다. `PaymentService.expireReservations`, `PaymentDeadlineService`. 상태 변경은 `updateIfStatus`(WHERE status = ?와 같은 역할)로 한쪽만 성공)
  - [x] 환불 (`RefundPolicy` + 경계값 테스트), 마이페이지 결제·환불 내역 (2026-12-03, `refund` 패키지, `GET /api/me/payments`, `POST /api/payments/{id}/refunds`. 결제·환불은 `KeyedLocks`로 지원서 단위 잠금 공유. 자동 재시도는 2차)
  - [x] 관리자 A-05 결제·환불 현황, A-01 대시보드 (2026-12-03, `GET /api/admin/payments?cohortId=`, `GET /api/admin/dashboard`. 결제 현황 서비스는 `refund` 패키지, 대시보드는 `dashboard` 패키지. 상태 필터는 화면에서, 시안의 기간 입력은 뺌)
  - [ ] 실제 메일 발송 (`LoggingMailer` 교체) → **보류 (2026-12-04), 이번 프로젝트에서는 하지 않음 (2026-12-07)**: 지금은 로그로 대신하고, 최종 마무리 단계에서 여유가 되면 추가. 후보는 Brevo(도메인 없이 보내는 사람 주소 인증만으로 발송 가능, HTTP API라 Render SMTP 차단과 무관)
  - [x] 배포 사이트에서 지원부터 환불까지 확인 (2026-12-03, 5·6단계 작업 중 사용자가 확인)
- [x] 시연용 시작 데이터 + DB 없이 마무리하는 결정 문서화 (2026-12-04, `DemoData`: 공개 데모 계정 `demo`/`demo1234!`(로그인 화면에 안내, 합격·심사중·불합격 지원서) + 로그인 불가 데모 회원 6명(확정·환불·만료·취소 등). `DEMO_DATA=false`로 끌 수 있고 테스트는 끔)
- [x] M5~. 2차 기능 (범위·순서 2026-12-04: 폐강 + 환불 재시도 → 얼리버드 + 쿠폰 → 사전 알림. Redis·k6 비교는 DB를 붙일 때, 설명회는 하지 않음. 2026-12-07: 사전 알림은 하지 않기로 하고 마무리)
  - [x] 폐강 배치 FR-EXT-04 + 환불 재시도 FR-RFD-05 (2026-12-04, `CohortCancellationService`(모집 마감 시각 판단, 확정 인원 = 찬 자리 - 결제 중), 폐강 기수의 심사중·합격 지원서는 상태 그대로 + 심사·결제 막기, 환불은 실패 후 5분 간격 최대 3번 + 관리자 "다시 시도" `POST /api/admin/refunds/{id}/retry`, 토스 `Idempotency-Key`. 데모: 서버 시작 직후 폐강되는 PM 5기, "처리 필요" 환불 1건, 데모 결제는 `DemoPaymentGateway`가 토스 없이 환불)
  - [x] 얼리버드 가격 FR-EXT-02 + 쿠폰 FR-EXT-03 (A-06) (2026-12-07, 얼리버드는 기수당 한 구간(`Cohort.earlyBirdPrice`·`earlyBirdEndAt`, A-03 폼), 금액은 `PaymentPrice`로 정가 → 얼리버드 → 쿠폰 순서, 결제 준비 시각 기준. 쿠폰은 `coupon` 패키지, 결제 화면에서 코드 입력, 1인 1회·총 수량, 사용 기록은 승인 직전(`CouponRepository.claim`)에 남기고 승인 실패·전액 환불이면 복원, 부분 환불은 복원 안 함. 금액 미리 보기 `GET /api/applications/{id}/payment-quote`, A-06은 목록·등록·사용 중지만. 데모 쿠폰 `WELCOME10`)
  - [ ] ~~모집 오픈 사전 알림 FR-NTF-02 (실제 메일과 함께)~~ → **하지 않음 (2026-12-07)**: 일정상 마무리. DB 수업 뒤 다시 검토
- [x] 마무리: 문서 정리, 최종 점검 (2026-12-07, 배포 사이트에서 얼리버드·쿠폰 확인. README에 기능·기술 결정·실행 방법 정리, CI 액션을 Node 24용 v5로 올림. 헤더 모집 안내 띠를 실제 데이터로, 관리자 화면 lazy 로딩 + 라이브러리 파일 분리로 번들 경고 해결. DB 연결은 DB 수업 뒤, 순서는 `docs/db-migration-guide.md`)

진행하면서 이 체크리스트와 결정 사항을 갱신한다.
