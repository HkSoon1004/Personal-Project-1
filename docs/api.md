# API 명세

`REQUIREMENTS.md` 9장의 API 목록 중 구현한 것을 요청·응답 예시와 함께 적는다.

## 공통

- 요청·응답 본문은 JSON이다. 응답 `Content-Type: application/json; charset=utf-8`
- 상태를 바꾸는 요청(POST·PUT·PATCH·DELETE)은 `Content-Type: application/json` 헤더가 있어야 한다. 없으면 `400 INVALID_INPUT`
  (본문이 없는 로그아웃도 헤더는 보낸다)
- 로그인은 세션 쿠키(`SESSION`, HttpOnly)로 유지한다. 프론트는 쿠키를 직접 다루지 않고 `fetch(..., { credentials: "include" })`만 쓴다.
- 에러 응답

  ```json
  { "code": "LOGIN_FAILED", "message": "아이디 또는 비밀번호가 올바르지 않습니다." }
  ```

  | 상황 | 응답 |
  | --- | --- |
  | 입력값 오류 | `400 INVALID_INPUT` (message에 어떤 값이 틀렸는지) |
  | 로그인이 필요한 API에 비로그인 | `401 UNAUTHORIZED` |
  | 없는 경로 | `404 NOT_FOUND` |
  | 예상하지 못한 오류 | `500 INTERNAL_ERROR` (상세 내용은 서버 로그에만) |

## 회원 (FR-MEM)

### 입력값 규칙

| 필드 | 규칙 | 저장 형태 |
| --- | --- | --- |
| loginId | 영문 소문자·숫자 4~20자 | 앞뒤 공백 제거 |
| password | 영문과 숫자를 섞어 8~64자 (UTF-8 72바이트 이하) | BCrypt 해시 |
| email | `x@y.z` 형식, 255자 이하 | 소문자로 저장 (대소문자만 다르면 같은 이메일) |
| name | 1~50자 | |
| phone | 0으로 시작하는 숫자 9~11자리. `-`, 공백 허용 | 숫자만 (`01012345678`) |
| zipCode | 숫자 5자리 | |
| address | 1~255자 | |
| addressDetail | 선택, 255자 이하 | 비어 있으면 `null` |

### POST `/api/auth/signup` 회원가입

```json
{
  "loginId": "user01",
  "password": "password1",
  "email": "user01@example.com",
  "name": "홍길동",
  "phone": "010-1234-5678",
  "zipCode": "06236",
  "address": "서울시 강남구 테헤란로 1",
  "addressDetail": "101호"
}
```

`201 Created` (가입만 하고 로그인은 되지 않는다)

```json
{
  "id": 1,
  "loginId": "user01",
  "email": "user01@example.com",
  "name": "홍길동",
  "phone": "01012345678",
  "zipCode": "06236",
  "address": "서울시 강남구 테헤란로 1",
  "addressDetail": "101호",
  "role": "USER"
}
```

에러: `400 INVALID_INPUT`, `409 DUPLICATE_LOGIN_ID`, `409 DUPLICATE_EMAIL`

### GET `/api/auth/check-login-id?loginId=user01` 아이디 중복확인

`200 OK` → `{ "available": true }` (사용 가능) / `{ "available": false }` (이미 사용 중)

형식이 틀린 아이디는 `400 INVALID_INPUT`

### GET `/api/auth/check-email?email=user01%40example.com` 이메일 중복확인

`200 OK` → `{ "available": true }` / `{ "available": false }`

형식이 틀린 이메일은 `400 INVALID_INPUT`. 대소문자는 구분하지 않는다.

### POST `/api/auth/login` 로그인

```json
{ "loginId": "user01", "password": "password1" }
```

`200 OK` + 세션 쿠키. 본문은 회원가입 응답과 같은 회원 정보다.

```
Set-Cookie: SESSION=<토큰>; Path=/; Max-Age=604800; HttpOnly; SameSite=Lax
```

- 세션은 로그인 시점부터 7일 유효하다 (사용해도 연장되지 않는다).
- 아이디가 없거나 비밀번호가 틀리면 둘 다 `401 LOGIN_FAILED` (어떤 아이디가 가입돼 있는지 알 수 없게)
- 빈 값은 `400 INVALID_INPUT`

### POST `/api/auth/logout` 로그아웃 (USER)

본문 없음. `204 No Content` + 쿠키 삭제 (`Set-Cookie: SESSION=; ...; Max-Age=0`)

### GET `/api/me` 내 정보 (USER)

`200 OK` → 회원가입 응답과 같은 회원 정보. 비로그인·세션 만료는 `401 UNAUTHORIZED`

프론트는 앱 시작 시 이 API로 로그인 상태를 확인한다 (200이면 로그인, 401이면 비로그인).

### PATCH `/api/me` 내 정보 수정 (USER, FR-MEM-04)

이름·연락처·주소만 바꿀 수 있다. 화면은 수정 폼의 값을 모두 보내고, 서버는 회원가입과 같은 입력값 규칙으로 모두 검사한다
(`addressDetail`만 선택). 아이디·이메일·비밀번호는 바꿀 수 없으며 본문에 넣어도 무시된다.

```json
{
  "name": "김철수",
  "phone": "010-9876-5432",
  "zipCode": "04524",
  "address": "서울시 중구 세종대로 110",
  "addressDetail": "3층"
}
```

`200 OK` → 바뀐 회원 정보 (회원가입 응답과 같은 형태)

에러: `400 INVALID_INPUT` (하나라도 틀리면 아무것도 바뀌지 않는다), `401 UNAUTHORIZED`

## 과정·기수 (FR-CRS)

- 비회원도 호출할 수 있다. 공개(`is_public`)된 과정만 나온다.
- 지금은 메모리 저장소라 서버가 뜰 때 예시 과정 6개(`SampleData`)를 넣는다. 재시작하면 처음 상태로 돌아간다.
- 날짜·시각은 Asia/Seoul 기준이다. 모집 시각은 `"2026-12-15T23:59:59"`, 교육 기간은 `"2027-01-04"` 형식이다.
- 기수 필드

  | 필드 | 설명 |
  | --- | --- |
  | status | `SCHEDULED`(모집 전) / `RECRUITING`(모집 중) / `CLOSED`(모집 마감) / `IN_PROGRESS` / `FINISHED` / `CANCELED`(폐강). 지원 버튼은 `RECRUITING`에서만 활성화 |
  | remainingSeats | 남은 자리 = 정원 - (선점 중 + 결제 완료) |
  | price | 정가 (원 단위 정수) |
  | earlyBirdPrice, earlyBirdEndAt | 얼리버드 가격과 마감 시각 (FR-EXT-02). 없으면 둘 다 `null`. 마감 시각 전에 결제를 시작하면 얼리버드 가격이고, 마감 시각 정각부터는 정가다. 화면은 마감 전일 때만 보여 준다 |

### GET `/api/courses?category=BACKEND` 과정 목록

`category`: `BACKEND` / `FRONTEND` / `DESIGN` / `PM`. 빼면 전체. 다른 값이면 `400 INVALID_INPUT`

`200 OK` (과정 id 순, 기수는 기수 번호 순. 카드에 보여 줄 기수는 화면이 고른다)

```json
[
  {
    "id": 1,
    "title": "백엔드 자바 스프링 부트캠프",
    "category": "BACKEND",
    "summary": "대용량 트래픽 처리와 MSA 설계까지 실무 아키텍처 완성",
    "cohorts": [
      {
        "id": 1,
        "generation": 12,
        "status": "RECRUITING",
        "recruitStartAt": "2026-11-20T00:00:00",
        "recruitEndAt": "2026-12-15T23:59:59",
        "startDate": "2027-01-04",
        "endDate": "2027-06-25",
        "capacity": 30,
        "remainingSeats": 8,
        "price": 4200000
      }
    ]
  }
]
```

### GET `/api/courses/{courseId}` 과정 상세 (U-03)

`200 OK`. 없거나 비공개인 과정, 숫자가 아닌 id는 `404 NOT_FOUND`

```json
{
  "id": 1,
  "title": "백엔드 자바 스프링 부트캠프",
  "category": "BACKEND",
  "summary": "대용량 트래픽 처리와 MSA 설계까지 실무 아키텍처 완성",
  "lead": "Java, Spring Boot, JPA를 기반으로 ...",
  "description": "단순 CRUD 구현을 넘어 ...",
  "highlights": [{ "label": "실습 중심 커리큘럼", "value": "640시간" }],
  "tools": ["Java 21", "Spring Boot", "JPA"],
  "curriculum": [
    { "period": "1~2개월차", "title": "Java 핵심과 객체지향 설계", "description": "컬렉션 프레임워크, ..." }
  ],
  "targetAudience": "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, ...",
  "faq": [],
  "cohorts": [ /* 목록 응답의 기수와 같은 형식 */ ]
}
```

### GET `/api/cohorts/{cohortId}` 기수 하나 + 과정 (U-05)

지원서 작성 화면 위쪽의 요약에 쓴다. `200 OK`. 없거나 비공개 과정의 기수는 `404 NOT_FOUND`

```json
{
  "course": { "id": 1, "title": "백엔드 자바 스프링 부트캠프", "category": "BACKEND" },
  "cohort": { /* 목록 응답의 기수와 같은 형식 */ }
}
```

## 지원서 (FR-APP)

- 로그인한 회원만 쓸 수 있다. 비로그인은 `401 UNAUTHORIZED`
- 지원서 상태는 `REQUIREMENTS.md` 5장 상태 머신을 따른다. 허용되지 않은 전이는 `400 INVALID_APPLICATION_STATUS`

  | status | 화면 표시 |
  | --- | --- |
  | `SUBMITTED` | 심사중 |
  | `ACCEPTED` | 합격·결제대기 (`paymentDueAt`까지 결제) |
  | `CONFIRMED` | 수강 확정 |
  | `COMPLETED` | 수료 (3차) |
  | `CANCELED` | 지원 취소 |
  | `REJECTED` | 불합격 |
  | `EXPIRED` | 기한 만료 |
  | `REFUNDED` | 환불 완료 |

- 지원서 응답 (아래 API가 모두 이 형식을 쓴다)

  ```json
  {
    "id": 1,
    "status": "SUBMITTED",
    "appliedAt": "2026-12-02T14:05:11",
    "reviewedAt": null,
    "paymentDueAt": null,
    "answers": {
      "motivation": "대용량 트래픽을 다루는 백엔드 개발자가 되고 싶습니다.",
      "experience": "Spring Boot로 동아리 출석 API를 만들었습니다.",
      "channel": "SEARCH"
    },
    "course": { "id": 1, "title": "백엔드 자바 스프링 부트캠프", "category": "BACKEND" },
    "cohort": { /* 과정 목록 응답의 기수와 같은 형식 */ }
  }
  ```

  `reviewedAt`은 합격·불합격 처리 시각, `paymentDueAt`은 합격 시 정해지는 결제 기한(합격 시각 + 72시간)이다. 둘 다 그 전에는 `null`

### POST `/api/cohorts/{cohortId}/applications` 지원서 제출 (FR-APP-01, 02)

| 필드 | 규칙 |
| --- | --- |
| motivation | 지원 동기. 필수, 2000자 이하 |
| experience | 관련 경험. 선택, 2000자 이하. 비어 있으면 `null` |
| channel | 유입 경로. 선택. `SEARCH`(검색) / `SNS`(SNS·개발자 커뮤니티) / `REFERRAL`(지인·수료생 추천) |

```json
{ "motivation": "...", "experience": "...", "channel": "SEARCH" }
```

`201 Created` → 지원서 응답 (status `SUBMITTED`)

에러

| 상황 | 응답 |
| --- | --- |
| 입력값 오류 | `400 INVALID_INPUT` |
| 없는 기수, 비공개 과정의 기수 | `404 NOT_FOUND` |
| 모집 중(`RECRUITING`)이 아닌 기수 | `400 COHORT_NOT_RECRUITING` |
| 같은 기수에 이미 지원 (취소한 지원서 포함) | `409 DUPLICATE_APPLICATION` |

모집 여부는 기수 상태(`RECRUITING`)로만 판단한다. 모집 마감 시각이 지나면 관리자가 기수 상태를 `CLOSED`로 바꾼다.

### GET `/api/me/applications` 내 지원 현황 (FR-APP-04, U-07)

`200 OK` → 지원서 응답 배열. 최근에 지원한 순

### GET `/api/applications/{applicationId}` 지원서 하나 (U-06)

`200 OK` → 지원서 응답. 다른 회원의 지원서는 `403 FORBIDDEN`, 없으면 `404 NOT_FOUND`

### DELETE `/api/applications/{applicationId}` 지원 취소 (FR-APP-03)

본문 없음 (`Content-Type: application/json` 헤더는 보낸다). 지원서를 지우지 않고 `CANCELED`로 바꾼다.

`200 OK` → 바뀐 지원서 응답

- 심사중(`SUBMITTED`)이 아니면 `400 INVALID_APPLICATION_STATUS`
- 다른 회원의 지원서는 `403 FORBIDDEN`
- 취소한 기수에는 다시 지원할 수 없다 (`409 DUPLICATE_APPLICATION`, ERD 1.4)

## 결제 (FR-PAY)

- 로그인한 회원만 쓸 수 있다. 비로그인은 `401 UNAUTHORIZED`, 다른 회원의 지원서·결제는 `403 FORBIDDEN`
- PG는 토스페이먼츠(테스트 모드)다. 흐름은 다음과 같다.
  1. 화면이 **결제 준비**를 호출한다. 서버가 주문 번호(`orderId`)와 금액을 정해 저장하고 자리를 10분 동안 선점한다.
  2. 화면이 받은 `orderId`, `orderName`, `amount`로 토스 결제창을 띄운다.
  3. 결제창이 성공 주소(`/payments/success?paymentKey=...&orderId=...&amount=...`)로 돌려보낸다.
  4. 화면이 그 세 값으로 **결제 승인**을 호출한다. 서버가 금액을 확인하고 토스 승인 API를 호출한다.
- 결제 상태: `READY`(선점 중) / `DONE`(승인) / `FAILED`(실패) / `EXPIRED`(10분 경과) / `CANCELED`·`PARTIAL_CANCELED`(환불)
- 자리 계산은 `db-design.md` 8장을 따른다. 준비 +1, 승인 그대로, 실패·만료 -1
- 서버가 1분마다 하는 일 (스케줄러, 서버 시작 5초 뒤 첫 실행)
  - 선점 10분이 지난 `READY` 결제를 `EXPIRED`로 바꾸고 자리를 반환한다
  - 결제 기한이 지난 `ACCEPTED` 지원서를 `EXPIRED`로 바꾼다. 기한 직전에 결제를 시작해 선점이 남아 있으면 선점이 끝날 때까지 기다린다
  - 결제 기한 24시간 전에 안내 메일을 한 번 보낸다
  - 모집 마감 시각이 지났는데 확정 인원이 최소 인원보다 적은 기수를 폐강하고 수강 확정자를 전액 환불한다 (아래 "폐강")
  - 실패한 환불을 다시 시도한다 (아래 "환불 재시도")
  - 폐강된 기수의 합격자는 기한 만료·안내 메일 대상에서 빠진다
- 서버가 잠들어 스케줄러가 못 돈 경우: 결제 준비에서 자리가 없으면 만료된 선점을 먼저 정리하고 다시 시도한다

### GET `/api/applications/{applicationId}/payment-quote?couponCode=WELCOME10` 결제 금액 미리 보기 (U-08, FR-EXT-02·03)

결제 화면의 금액 요약에 쓴다. `couponCode`는 선택(대소문자 구분 없음). 자리를 잡거나 쿠폰을 쓰지는 않는다.

`200 OK`

```json
{
  "regularPrice": 4200000,
  "earlyBirdDiscount": 420000,
  "earlyBirdEndAt": "2026-12-13T23:59:59",
  "couponCode": "WELCOME10",
  "couponName": "신규 회원 10% 할인",
  "couponDiscount": 378000,
  "amount": 3402000
}
```

- 계산 순서: 정가 → 얼리버드 가격(기간 안이면) → 쿠폰 할인 (2026-12-07 결정). 정률 쿠폰은 원 단위 아래를 버린다
- 쿠폰을 써도 최소 결제 금액 100원은 남긴다 (0원 결제는 PG로 결제할 수 없다)
- `earlyBirdEndAt`: 얼리버드 기간이면 마감 시각, 아니면 `null`. 쿠폰이 없으면 `couponCode`, `couponName`은 `null`, `couponDiscount`는 `0`
- 실제 금액은 결제 준비 때 다시 계산한다. 미리 보기와 결제 준비 사이에 얼리버드가 끝나면 금액이 달라질 수 있다

에러

| 상황 | 응답 |
| --- | --- |
| 쓸 수 없는 쿠폰. `message`가 이유: 없는 코드 / 사용 기간이 아니거나 사용 중지됨 / 이미 사용함 / 모두 소진됨 | `400 COUPON_NOT_AVAILABLE` |
| 남의 지원서 | `403 FORBIDDEN` |
| 없는 지원서 | `404 NOT_FOUND` |

### POST `/api/applications/{applicationId}/payments` 결제 준비 (FR-PAY-01~03)

```json
{ "couponCode": "WELCOME10" }
```

본문은 선택이다. 쿠폰을 안 쓰면 본문을 비우거나 `{ "couponCode": null }`을 보낸다.

`201 Created`

```json
{
  "paymentId": 1,
  "applicationId": 1,
  "orderId": "CF-3f1c2a4e-8b7d-4c39-9a51-2e6f0d7b1c88",
  "orderName": "백엔드 자바 스프링 부트캠프 12기",
  "amount": 4200000,
  "reservedUntil": "2026-12-03T10:10:00"
}
```

- 금액은 서버가 이 시각의 가격(얼리버드)과 쿠폰으로 계산한다 (미리 보기와 같은 규칙). 화면이 보낸 금액은 쓰지 않는다.
- 쿠폰은 여기서 확인만 하고, 사용 기록은 결제 승인 직전에 남긴다. 그래서 선점이 만료되거나 결제가 실패하면 쿠폰은 쓰지 않은 상태로 남는다.
- 이미 선점 중인 결제가 있으면(결제창을 닫고 다시 누른 경우) 자리를 새로 잡지 않는다. 이전 결제는 `FAILED`("새 결제 시도로 대체됨")로 닫고 새 주문 번호를 준다.
- 선점 시간이 지난 결제가 남아 있으면 여기서 `EXPIRED`로 바꾸고 자리를 반환한 뒤 다시 선점한다.

에러

| 상황 | 응답 |
| --- | --- |
| 합격(`ACCEPTED`) 상태가 아님 | `400 INVALID_APPLICATION_STATUS` |
| 결제 기한(`paymentDueAt`)이 지남 | `400 PAYMENT_DEADLINE_PASSED` |
| 남은 자리 없음 (지원서는 `ACCEPTED`로 남는다) | `409 COHORT_FULL` |
| 폐강된 기수 | `409 COHORT_CANCELED` |
| 쓸 수 없는 쿠폰 (자리를 잡지 않는다) | `400 COUPON_NOT_AVAILABLE` |
| 없는 지원서 | `404 NOT_FOUND` |

### POST `/api/payments/confirm` 결제 승인 (FR-PAY-04~07)

```json
{ "paymentKey": "tgen_20261203100005abcd", "orderId": "CF-3f1c...", "amount": 4200000 }
```

| 필드 | 규칙 |
| --- | --- |
| paymentKey | 결제창이 돌려준 결제 키. 필수, 200자 이하 |
| orderId | 결제 준비에서 받은 주문 번호. 필수 |
| amount | 결제창이 돌려준 금액. 필수, 1 이상. 저장된 금액과 다르면 승인하지 않는다 |

`200 OK`

```json
{
  "paymentId": 1,
  "applicationId": 1,
  "orderId": "CF-3f1c...",
  "orderName": "백엔드 자바 스프링 부트캠프 12기",
  "amount": 4200000,
  "status": "DONE",
  "method": "카드",
  "approvedAt": "2026-12-03T10:00:05",
  "applicationStatus": "CONFIRMED"
}
```

- 같은 요청이 다시 오면(새로고침 등) 토스를 다시 부르지 않고 같은 응답을 준다 (멱등).
- 토스 승인 후 서버 저장에 실패하면(지원서가 그사이 기한 만료된 경우 포함) 토스 결제를 취소하고 결제를 `CANCELED`로 바꾼 뒤 `400 PAYMENT_FAILED`를 준다 (보상 처리).
- 토스가 승인하는 사이에 선점 10분이 지나 스케줄러가 만료시켰으면 토스 결제를 취소하고 `400 PAYMENT_RESERVATION_EXPIRED`를 준다.
- 토스에서 응답을 받지 못하면(연결 실패·시간 초과) 혹시 승인됐을 경우를 대비해 취소를 요청하고 `400 PAYMENT_FAILED`를 준다.
- 쿠폰을 쓴 결제: 토스 승인을 부르기 직전에 쿠폰 사용을 기록한다(1인 1회, 총 수량 확인을 한 번에). 승인이 실패하거나 위의 보상 처리로 취소되면 쿠폰을 복원한다.

에러

| 상황 | 응답 |
| --- | --- |
| 입력값 오류 | `400 INVALID_INPUT` |
| 없는 주문 번호 | `404 NOT_FOUND` |
| 금액이 저장된 금액과 다름 (결제는 `READY`로 남는다) | `400 PAYMENT_AMOUNT_MISMATCH` |
| 이미 승인·실패·만료된 결제 (같은 `paymentKey`로 다시 온 승인 요청은 제외) | `409 PAYMENT_ALREADY_PROCESSED` |
| 선점 10분이 지남 (자리를 반환한다) | `400 PAYMENT_RESERVATION_EXPIRED` |
| 토스가 거절 (자리를 반환한다. `message`는 토스의 안내 문장) | `400 PAYMENT_FAILED` |
| 결제창을 연 사이에 기수가 폐강됨 (토스를 부르지 않고 결제를 `FAILED`로 바꾸고 자리를 반환한다) | `409 COHORT_CANCELED` |
| 결제창을 연 사이에 쿠폰이 모두 쓰였거나 다른 결제에서 먼저 씀 (토스를 부르지 않고 결제를 `FAILED`로 바꾸고 자리를 반환한다) | `400 COUPON_NOT_AVAILABLE` |

## 환불 (FR-RFD)

- 로그인한 회원만 쓸 수 있다. 다른 회원의 결제는 `403 FORBIDDEN`
- 환불액은 `RefundPolicy`가 계산한다 (`REQUIREMENTS.md` 6장). 날짜 세는 법:
  - 총 교육 기간 = 개강일 ~ 종강일 날수 (두 날 모두 포함), 경과 일수 = 개강일 ~ 요청일 날수 (개강일 당일 = 1일)
  - "1/3 경과 전" = 경과 일수 × 3 < 총 기간, "1/2 경과 전" = 경과 일수 × 2 < 총 기간
  - 환불액의 원 단위 아래는 버린다

### GET `/api/me/payments` 결제·환불 내역 (U-07)

승인된 적 있는 결제(`DONE`, `PARTIAL_CANCELED`, `CANCELED`)만 최근 결제 순으로 준다. 준비·실패·만료된 시도는 빠진다.

`200 OK`

```json
[
  {
    "paymentId": 1,
    "applicationId": 1,
    "orderId": "CF-3f1c...",
    "orderName": "백엔드 자바 스프링 부트캠프 12기",
    "amount": 4200000,
    "method": "카드",
    "status": "DONE",
    "approvedAt": "2026-12-03T10:00:05",
    "refundableAmount": 4200000,
    "refundRule": "개강 전 · 결제액 전액 환불",
    "refund": null
  }
]
```

- `refundableAmount`, `refundRule`: 지금 환불을 요청하면 돌려받는 금액과 적용 규정. 결제 완료(`DONE`)이고 처리 중인 환불이 없을 때만 값이 있고, `0`이면 환불할 수 없다
- `refund`: 마지막 환불 기록 `{ id, amount, reason, status(REQUESTED/DONE/FAILED), requestedAt, refundedAt, retryCount, needsAction }`. 없으면 `null`
  - 결제가 `DONE`인데 `refund.status`가 `FAILED`면 "환불 처리 중"이다 (서버가 자동으로 다시 시도한다)
  - `needsAction`: 자동 재시도 3번이 모두 실패해 관리자가 처리해야 함. 회원 화면에는 그래도 "환불 처리 중"으로 보인다

### POST `/api/payments/{paymentId}/refunds` 환불 요청 (FR-RFD-01~04)

```json
{ "reason": "개인 사정" }
```

`reason`은 선택, 255자 이하. 비우면(`{}`) "회원 요청"으로 저장한다.

`200 OK` → 내역과 같은 형식의 결제 한 건. 전액 환불이면 `status` `CANCELED`, 일부만 돌려주면 `PARTIAL_CANCELED`

- 토스 취소 API를 부른다. 전액이면 취소 금액 없이, 일부면 `cancelAmount`를 보낸다
- 토스에 `Idempotency-Key` 헤더(`refund-{주문 번호}-{환불 id}`)를 함께 보낸다. 같은 환불을 다시 시도할 때 같은 키를 쓰므로, 응답을 못 받은 요청이 토스에서는 처리됐더라도 두 번 환불되지 않는다
- 성공하면 지원서는 `REFUNDED`가 되고 자리를 반환하며 환불 완료 메일을 보낸다
- 토스 취소가 실패해도 오류로 응답하지 않는다. 환불을 `FAILED`로 기록하고 `200 OK`로 결제 한 건(`status` `DONE`, `refund.status` `FAILED`)을 준다. 서버가 자동으로 다시 시도하고(아래 "환불 재시도"), 결제·지원서는 환불이 끝날 때 바뀐다

에러

| 상황 | 응답 |
| --- | --- |
| 없는 결제 | `404 NOT_FOUND` |
| 처리 중인 환불이 있음 (자동 재시도를 기다리는 중 포함) | `409 REFUND_IN_PROGRESS` |
| 결제 완료(`DONE`)가 아님 (이미 환불함 등) | `409 PAYMENT_ALREADY_PROCESSED` |
| 환불 규정상 돌려줄 금액이 없음 (교육 기간 1/2 경과 후) | `400 REFUND_NOT_ALLOWED` |

### 쿠폰 복원 (FR-EXT-03, 2026-12-07)

- 쿠폰을 쓴 결제를 **전액 환불**(개강 전 환불, 폐강)하면 쿠폰을 복원해 다시 쓸 수 있다
- **부분 환불**(개강 후 환불)은 쿠폰을 사용한 것으로 둔다
- 환불액은 실제로 결제한 금액(얼리버드·쿠폰 할인 후)을 기준으로 계산한다

### 환불 재시도 (FR-RFD-05, 2026-12-04)

- 토스 취소가 실패한 환불(`FAILED`)은 실패한 시각부터 **5분 뒤에 자동으로 다시 시도**한다 (스케줄러, 1분마다 확인). 자동 재시도는 **최대 3번**이다
- 다시 시도할 때 환불액은 처음 요청할 때 정한 금액을 그대로 쓴다 (그사이 환불 규정 구간이 바뀌어도 같다)
- 3번 모두 실패하면 더 자동으로 하지 않고 관리자 결제·환불 현황에 "처리 필요"(`needsAction` = `true`)로 보인다. 관리자가 "다시 시도"를 누를 수 있다
- 처리 중인 환불이 있는 결제에는 회원이 새 환불을 요청할 수 없다 (`409 REFUND_IN_PROGRESS`)

## 폐강 (FR-EXT-04, 2026-12-04)

서버 스케줄러가 1분마다 확인한다. API는 없다.

- 대상: 모집 마감 시각(`recruitEndAt`)이 지났고 아직 개강 전(`RECRUITING`, `CLOSED`)인 기수
- 확정 인원 = 찬 자리(`reservedCount`) - 결제 중(`READY`)인 자리. 확정 인원이 최소 개강 인원(`minCapacity`)보다 적으면 기수를 `CANCELED`로 바꾼다
- 수강 확정자: 결제액 **전액**을 환불한다 (환불 규정의 "폐강" 칸, 사유 "폐강"). 환불이 실패하면 위의 환불 재시도가 이어서 처리한다
- 심사중·합격(결제 대기) 지원서: 상태를 바꾸지 않는다. 대신 기수가 폐강이면 심사(`409 COHORT_CANCELED`)·결제 준비·결제 승인이 막히고, 결제 기한 만료·안내 메일 대상에서 빠진다. 화면은 "폐강"으로 보여 준다
- 진행 중이던 지원자(심사중·합격·수강 확정) 모두에게 폐강 안내 메일을 보낸다 (지금은 서버 로그)

## 관리자 과정·기수 (FR-ADM-01~03)

- 모두 관리자(`ADMIN`)만 호출할 수 있다. 비로그인은 `401 UNAUTHORIZED`, 일반 회원은 `403 FORBIDDEN`
- 관리자 계정은 서버 시작 시 환경 변수 `ADMIN_LOGIN_ID`, `ADMIN_PASSWORD`로 만든다 (`docs/deploy.md`)
- 입력값이 규칙에 맞지 않으면 `400 INVALID_INPUT`이고, message에 어느 항목이 틀렸는지 적는다.

### GET `/api/admin/courses` 과정 목록 (A-02)

비공개 과정을 포함해 id 순으로 준다.

```json
[{ "id": 1, "title": "백엔드 자바 스프링 부트캠프", "category": "BACKEND", "isPublic": true, "cohortCount": 2 }]
```

### GET `/api/admin/courses/{courseId}` 과정 상세 (수정 폼용)

사용자용 상세(`GET /api/courses/{id}`)와 같은 내용 + `isPublic`. 기수 목록은 없다. 없는 과정은 `404 NOT_FOUND`

### POST `/api/admin/courses` 과정 등록 · PUT `/api/admin/courses/{courseId}` 과정 수정

수정은 모든 항목을 다시 보낸다(덮어쓰기). **비공개 처리도 수정으로 한다** (`isPublic: false`).

```json
{
  "title": "데이터 엔지니어링 부트캠프",
  "category": "BACKEND",
  "summary": "배치와 스트리밍 파이프라인 설계",
  "lead": "데이터 파이프라인을 직접 설계하는 6개월 과정입니다.",
  "description": "수집부터 적재, 서빙까지 경험합니다.",
  "highlights": [{ "label": "실습 중심 커리큘럼", "value": "600시간" }],
  "tools": ["Python", "Kafka"],
  "curriculum": [{ "period": "1~2개월차", "title": "파이프라인 기초", "description": "배치 처리" }],
  "targetAudience": "SQL 기초를 아는 분",
  "faq": [{ "question": "...", "answer": "..." }],
  "isPublic": true
}
```

| 필드 | 규칙 |
| --- | --- |
| title | 필수, 100자 이하 |
| category | 필수, `BACKEND` / `FRONTEND` / `DESIGN` / `PM` |
| summary · lead · description · targetAudience | 필수, 각각 255 · 500 · 5000 · 2000자 이하 |
| highlights | 6개까지. label·value 각 30자 이하 |
| tools | 20개까지. 각 30자 이하 |
| curriculum | 12개까지. period 30자, title 100자, description 1000자 이하 |
| faq | 20개까지. question 200자, answer 2000자 이하 |
| isPublic | 빼면 `false`(비공개) |

- 목록 항목을 빼고 보내면 빈 목록으로 저장한다. 모든 글자는 앞뒤 공백을 지운다.
- 응답: 등록 `201 Created`, 수정 `200 OK`. 본문은 과정 상세와 같다.

### GET `/api/admin/cohorts?courseId=1&status=RECRUITING` 기수 목록 (A-03)

둘 다 선택. 과정 id, 기수 번호 순. `status`가 없는 값이면 `400 INVALID_INPUT`

```json
[
  {
    "id": 1,
    "courseId": 1,
    "courseTitle": "백엔드 자바 스프링 부트캠프",
    "generation": 12,
    "status": "RECRUITING",
    "nextStatus": "CLOSED",
    "recruitStartAt": "2026-11-20T00:00:00",
    "recruitEndAt": "2026-12-15T23:59:59",
    "startDate": "2027-01-04",
    "endDate": "2027-06-25",
    "capacity": 30,
    "minCapacity": 10,
    "reservedCount": 22,
    "remainingSeats": 8,
    "price": 4200000,
    "earlyBirdPrice": 3780000,
    "earlyBirdEndAt": "2026-12-13T23:59:59"
  }
]
```

- `reservedCount`: 선점 중 + 결제 완료된 자리 수 (사용자 API에는 없다)
- `nextStatus`: 상태 변경 버튼에 쓸 다음 상태. 더 바꿀 수 없으면 `null`

### POST `/api/admin/cohorts` 기수 등록 · PUT `/api/admin/cohorts/{cohortId}` 기수 수정

```json
{
  "courseId": 1,
  "generation": 14,
  "recruitStartAt": "2027-03-01T00:00:00",
  "recruitEndAt": "2027-03-31T23:59:59",
  "startDate": "2027-04-12",
  "endDate": "2027-10-01",
  "capacity": 30,
  "minCapacity": 10,
  "price": 4200000,
  "earlyBirdPrice": 3780000,
  "earlyBirdEndAt": "2027-03-15T23:59:59"
}
```

- `earlyBirdPrice`, `earlyBirdEndAt`(얼리버드, FR-EXT-02)는 선택이고 둘 다 넣거나 둘 다 빼야 한다. 그 밖의 항목은 모두 필수. 새 기수는 `SCHEDULED`(모집 전), 찬 자리 0으로 시작한다.
- 규칙: 모집 시작 < 모집 마감, 개강일 ≤ 종강일, 정원 ≥ 1, 1 ≤ 최소 개강 인원 ≤ 정원, 가격 ≥ 0, 0 < 얼리버드 가격 < 정가, 얼리버드 마감 > 모집 시작 → 어기면 `400 INVALID_INPUT`
- 가격을 바꿔도 이미 결제 준비·승인된 결제의 금액은 그대로다
- 같은 과정에 같은 기수 번호가 있으면 `409 DUPLICATE_COHORT_GENERATION`. 없는 과정은 `404 NOT_FOUND`
- 수정: 상태와 찬 자리는 바뀌지 않는다. 기수의 과정(`courseId`)은 바꿀 수 없고, 정원을 찬 자리보다 줄일 수 없다 (`400 INVALID_INPUT`)
- 응답: 등록 `201 Created`, 수정 `200 OK`. 본문은 기수 목록의 한 항목과 같다.

### PATCH `/api/admin/cohorts/{cohortId}/status` 기수 상태 변경

```json
{ "status": "RECRUITING" }
```

한 단계씩 앞으로만 바꿀 수 있다: `SCHEDULED → RECRUITING → CLOSED → IN_PROGRESS → FINISHED`.
건너뛰기·되돌리기·같은 상태, 그리고 폐강(`CANCELED`, 폐강 배치만 처리. 아래 "폐강")은 `400 INVALID_COHORT_STATUS`.
`200 OK` → 바뀐 기수 (기수 목록의 한 항목과 같은 형식)

## 관리자 지원자 심사 (FR-REV-01~04)

- 관리자만 쓸 수 있다. 비로그인 `401 UNAUTHORIZED`, 일반 회원 `403 FORBIDDEN`
- 심사는 한 명씩 한다 (2026-12-02 결정, 일괄 처리 없음)
- 합격자 수는 정원을 넘을 수 있다 (FR-REV-04). 자리는 결제를 시작할 때 선점한다 (M4)

### GET `/api/admin/cohorts/{cohortId}/applications?status=SUBMITTED` 기수별 지원자 목록 (A-04)

`status`는 빼면 전체. 지원서 상태가 아닌 값은 `400 INVALID_INPUT`, 없는 기수는 `404 NOT_FOUND`

`200 OK`

```json
{
  "cohort": { /* 관리자 기수 목록 응답과 같은 형식 (courseTitle, capacity, reservedCount 등) */ },
  "counts": {
    "SUBMITTED": 14, "ACCEPTED": 6, "CONFIRMED": 22, "COMPLETED": 0,
    "CANCELED": 1, "REJECTED": 3, "EXPIRED": 0, "REFUNDED": 0
  },
  "applications": [
    {
      "id": 12,
      "status": "SUBMITTED",
      "appliedAt": "2026-12-02T14:05:11",
      "reviewedAt": null,
      "paymentDueAt": null,
      "answers": { "motivation": "...", "experience": null, "channel": "SEARCH" },
      "applicant": { "id": 3, "name": "김서연", "email": "seoyeon@example.com", "phone": "01048219034" }
    }
  ]
}
```

- `counts`: 상태별 지원서 수. `status` 필터와 상관없이 기수 전체를 세고, 모든 상태가 들어 있다
- `applications`: `status`에 맞는 지원서. 최근에 지원한 순. 지원자 주소는 넣지 않는다

### PATCH `/api/admin/applications/{applicationId}/review` 합격·불합격 (FR-REV-02, 03)

```json
{ "result": "ACCEPTED" }
```

`result`: `ACCEPTED`(합격) 또는 `REJECTED`(불합격). 다른 값이나 빈 값은 `400 INVALID_INPUT`

`200 OK` → 바뀐 지원서 (목록의 `applications` 항목과 같은 형식)

- 합격하면 `paymentDueAt` = 심사 시각 + 72시간. `reviewedAt`은 합격·불합격 모두 기록한다
- 심사중(`SUBMITTED`)이 아니면 `400 INVALID_APPLICATION_STATUS` (이미 심사했거나 회원이 취소한 지원서)
- 폐강된 기수의 지원서는 `409 COHORT_CANCELED`
- 없는 지원서는 `404 NOT_FOUND`
- 처리 후 회원에게 안내 메일을 보낸다 (FR-NTF-01). **지금은 실제로 보내지 않고 서버 로그에 내용을 남긴다** (실제 발송은 보류) (`LoggingMailer`, 받는 사람 이메일은 일부 가림). 메일이 실패해도 심사 결과는 저장된다

## 관리자 결제·환불 현황 (FR-ADM-05)

### GET `/api/admin/payments?cohortId=` 결제·환불 현황 (A-05)

`cohortId`를 빼면 모든 기수. 승인된 적 있는 결제(`DONE`, `PARTIAL_CANCELED`, `CANCELED`)만 최근 결제 순으로 준다.

`200 OK`

```json
{
  "summary": { "paymentCount": 1, "paidAmount": 4200000, "refundedAmount": 4200000, "netAmount": 0 },
  "payments": [
    {
      "paymentId": 1,
      "applicationId": 1,
      "cohortId": 1,
      "orderId": "CF-3f1c...",
      "orderName": "백엔드 자바 스프링 부트캠프 12기",
      "member": { "id": 2, "loginId": "user01", "name": "김서연" },
      "amount": 4200000,
      "method": "카드",
      "status": "CANCELED",
      "approvedAt": "2026-12-03T10:00:05",
      "refund": { "id": 1, "amount": 4200000, "reason": "회원 요청", "status": "DONE", "requestedAt": "2026-12-03T11:00:00", "refundedAt": "2026-12-03T11:00:00", "retryCount": 0, "needsAction": false }
    }
  ]
}
```

- `summary`: 목록 전체의 합계. `refundedAmount`는 환불 완료(`refund.status` = `DONE`)만 더한다
- `refund`: 마지막 환불 기록. 결제가 `DONE`인데 `refund.status`가 `FAILED`면 화면에 "환불 처리 중"(자동 재시도 대기), `needsAction`이면 "처리 필요"로 보인다
- 화면의 상태 필터(결제 완료·부분 환불·환불 완료·환불 처리 중·처리 필요)는 받은 목록을 화면에서 거른다
- 없는 기수는 `404 NOT_FOUND`, 관리자가 아니면 `403 FORBIDDEN`

### POST `/api/admin/refunds/{refundId}/retry` 실패한 환불 다시 시도 (FR-RFD-05)

본문 없음. 실패한(`FAILED`) 환불을 자동 재시도 횟수와 관계없이 바로 다시 시도한다 (같은 멱등 키).

`200 OK` → 바뀐 결제 한 건 (목록의 `payments` 항목과 같은 형식). 이번에도 실패하면 `refund.status`가 `FAILED`로 남는다

- 없는 환불은 `404 NOT_FOUND`, 실패한 환불이 아니면(이미 완료 등) `409 PAYMENT_ALREADY_PROCESSED`

## 관리자 대시보드 (FR-ADM-04)

### GET `/api/admin/dashboard` 대시보드 요약 (A-01)

`200 OK`

```json
{
  "recruitingCohortCount": 2,
  "pendingReviewCount": 3,
  "pendingPaymentCount": 1,
  "weeklyRefundCount": 0,
  "recruitingCohorts": [
    {
      "cohortId": 1, "courseTitle": "백엔드 자바 스프링 부트캠프", "generation": 12,
      "recruitEndAt": "2026-12-15T23:59:00",
      "applicationCount": 4, "pendingReviewCount": 3, "pendingPaymentCount": 1, "confirmedCount": 0, "capacity": 30
    }
  ],
  "recentPayments": []
}
```

- `pendingReviewCount`(심사중), `pendingPaymentCount`(합격·결제 대기): 모든 기수 합
- `weeklyRefundCount`: 이번 주 월요일 0시(서울 기준)부터 요청된 환불 수 (실패 포함)
- `recruitingCohorts`: 모집 중 기수, 모집 마감이 빠른 순. `applicationCount`는 회원이 취소한 지원을 뺀 수
- `recentPayments`: 최근 결제 5건, 형식은 결제·환불 현황의 `payments`와 같다

## 관리자 쿠폰 (FR-EXT-03, A-06, 2026-12-07)

- 관리자가 쿠폰 코드를 만들면 회원이 결제 화면(U-08)에서 코드를 입력해 쓴다
- 한 회원은 같은 쿠폰을 한 번만, 모든 회원을 합쳐 총 수량까지 쓸 수 있다. 사용 여부는 결제 승인 때 정해진다 (위 "결제")
- 이미 쓰인 쿠폰의 할인 값이 바뀌면 헷갈리므로 **수정은 없고 사용 중지만** 할 수 있다
- 지금은 메모리 저장소라 서버가 뜰 때 시연용 쿠폰 4개(`DemoData`)를 넣는다: `WELCOME10`(10%, 로그인 화면에 안내), `CAREER300K`(30만원), 기간이 지난 `AUTUMN2026`, 사용 중지한 `TEST5000`

### GET `/api/admin/coupons` 쿠폰 목록

최근에 만든 순.

```json
[
  {
    "id": 1,
    "code": "WELCOME10",
    "name": "신규 회원 10% 할인",
    "discountType": "RATE",
    "discountValue": 10,
    "validFrom": "2026-12-06T09:00:00",
    "validUntil": "2027-03-06T09:00:00",
    "totalQuantity": 100,
    "usedCount": 1,
    "status": "ACTIVE"
  }
]
```

- `usedCount`: 지금 쓰이고 있는 수 (복원된 사용은 빼고)
- `status`: 저장하지 않고 지금 시각과 사용 수로 계산한다. `SCHEDULED`(사용 전) / `ACTIVE`(사용 중) / `SOLD_OUT`(소진) / `EXPIRED`(기간 만료) / `STOPPED`(사용 중지)

### POST `/api/admin/coupons` 쿠폰 등록

```json
{
  "code": "WELCOME10",
  "name": "신규 회원 10% 할인",
  "discountType": "RATE",
  "discountValue": 10,
  "validFrom": "2026-12-01T00:00:00",
  "validUntil": "2026-12-31T23:59:59",
  "totalQuantity": 100
}
```

| 필드 | 규칙 |
| --- | --- |
| code | 영문·숫자·`-`·`_` 4~20자. 소문자로 보내도 대문자로 저장한다 |
| name | 50자 이하 |
| discountType | `RATE`(정률) / `FIXED`(정액) |
| discountValue | 정률이면 1~99(%), 정액이면 1 이상(원) |
| validFrom, validUntil | 사용 기간. 시작과 마감 시각을 모두 포함한다. 시작 < 마감 |
| totalQuantity | 1 이상 |

- `201 Created`, 본문은 목록의 한 항목과 같다
- 규칙을 어기면 `400 INVALID_INPUT`, 같은 코드가 있으면 `409 DUPLICATE_COUPON_CODE`

### PATCH `/api/admin/coupons/{couponId}/deactivate` 사용 중지

본문 없음. `200 OK`, 본문은 목록의 한 항목(`status`: `STOPPED`). 이미 이 쿠폰으로 결제한 건은 그대로다. 없는 쿠폰은 `404 NOT_FOUND`
