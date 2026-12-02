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

## 과정·기수 (FR-CRS)

- 비회원도 호출할 수 있다. 공개(`is_public`)된 과정만 나온다.
- 지금은 메모리 저장소라 서버가 뜰 때 예시 과정 6개(`SampleData`)를 넣는다. 재시작하면 처음 상태로 돌아간다.
- 날짜·시각은 Asia/Seoul 기준이다. 모집 시각은 `"2026-12-15T23:59:59"`, 교육 기간은 `"2027-01-04"` 형식이다.
- 기수 필드

  | 필드 | 설명 |
  | --- | --- |
  | status | `SCHEDULED`(모집 전) / `RECRUITING`(모집 중) / `CLOSED`(모집 마감) / `IN_PROGRESS` / `FINISHED` / `CANCELED`(폐강). 지원 버튼은 `RECRUITING`에서만 활성화 |
  | fundingType | `SELF`(자비) / `GOVERNMENT`(국비) |
  | remainingSeats | 남은 자리 = 정원 - (선점 중 + 결제 완료) |
  | price | 원 단위 정수 |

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
        "fundingType": "SELF",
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
