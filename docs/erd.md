# ERD

부트캠프 교육 커머스 플랫폼의 테이블 설계다.

- 1차 확정: 2026-11-24
- 테이블 작성 규칙(네이밍, 타입, 공통 컬럼, 제약 이름)과 결제·정원 처리 규칙은 [`db-design.md`](db-design.md)를 따른다.
- 이 문서를 바꾸면 `db/migration/`에 새 마이그레이션 파일을 추가하고, `REQUIREMENTS.md` 8장 요약도 함께 고친다.

## 1. 1차 ERD

```mermaid
erDiagram
    MEMBER ||--o{ APPLICATION : "지원한다"
    MEMBER ||--o{ LOGIN_SESSION : "로그인한다"
    COURSE ||--o{ COHORT : "기수를 갖는다"
    COHORT ||--o{ APPLICATION : "지원을 받는다"
    APPLICATION ||--o{ PAYMENT : "결제를 시도한다"
    PAYMENT ||--o{ REFUND : "환불된다"

    MEMBER {
        bigint id PK
        varchar login_id UK
        varchar email UK
        varchar password_hash
        varchar name
        varchar phone
        varchar zip_code
        varchar address
        varchar address_detail
        varchar role
    }
    COURSE {
        bigint id PK
        varchar title
        varchar category
        varchar summary
        varchar lead
        text description
        json highlights
        json tools
        json curriculum
        text target_audience
        json faq
        varchar thumbnail_url
        boolean is_public
    }
    COHORT {
        bigint id PK
        bigint course_id FK
        int generation
        datetime recruit_start_at
        datetime recruit_end_at
        date start_date
        date end_date
        int capacity
        int min_capacity
        int reserved_count
        bigint price
        varchar status
    }
    APPLICATION {
        bigint id PK
        bigint member_id FK
        bigint cohort_id FK
        varchar status
        json answers
        datetime payment_due_at
        datetime payment_reminder_sent_at
        datetime reviewed_at
    }
    PAYMENT {
        bigint id PK
        bigint application_id FK
        varchar order_id UK
        varchar payment_key UK
        bigint amount
        varchar method
        varchar status
        datetime reserved_until
        datetime approved_at
        varchar fail_reason
    }
    REFUND {
        bigint id PK
        bigint payment_id FK
        bigint amount
        varchar reason
        varchar status
        int retry_count
        datetime refunded_at
    }
    LOGIN_SESSION {
        bigint id PK
        bigint member_id FK
        char token_hash UK
        datetime expires_at
    }
```

다이어그램에서는 공통 컬럼(`created_at`, `updated_at`)을 생략했다.

### 1.1 member (회원)

| 컬럼 | 타입 | NULL | 설명 |
| --- | --- | --- | --- |
| id | BIGINT AUTO_INCREMENT | N | PK |
| login_id | VARCHAR(20) | N | 로그인 아이디. 영문 소문자·숫자 4~20자. `uk_member_login_id` |
| email | VARCHAR(255) | N | 연락용 이메일. `uk_member_email` |
| password_hash | VARCHAR(60) | N | BCrypt 해시(항상 60자). 원문 비밀번호는 저장하지 않는다 |
| name | VARCHAR(50) | N | |
| phone | VARCHAR(20) | N | 숫자만 저장 (예: `01012345678`) |
| zip_code | VARCHAR(10) | N | 우편번호 (5자리) |
| address | VARCHAR(255) | N | 기본 주소 (도로명) |
| address_detail | VARCHAR(255) | Y | 상세 주소 (동·호수 등, 선택) |
| role | VARCHAR(30) | N | `USER` / `ADMIN` |

### 1.2 course (과정)

| 컬럼 | 타입 | NULL | 설명 |
| --- | --- | --- | --- |
| id | BIGINT AUTO_INCREMENT | N | PK |
| title | VARCHAR(100) | N | |
| category | VARCHAR(30) | N | `BACKEND` / `FRONTEND` / `DESIGN` / `PM` |
| summary | VARCHAR(255) | N | 목록 카드에 보이는 한 줄 소개 |
| lead | VARCHAR(500) | N | 상세 상단의 소개 문단 |
| description | TEXT | N | 상세 "과정 소개" 본문 |
| highlights | JSON | N | 핵심 수치. 예: `[{"label": "실습 중심 커리큘럼", "value": "640시간"}]` |
| tools | JSON | N | 사용 도구. 예: `["Java 21", "Spring Boot"]` |
| curriculum | JSON | N | 커리큘럼 카드. 예: `[{"period": "1~2개월차", "title": "...", "description": "..."}]` |
| target_audience | TEXT | N | 지원 대상 |
| faq | JSON | N | 기본 `[]`. 예: `[{"question": "...", "answer": "..."}]` |
| thumbnail_url | VARCHAR(500) | Y | 카드 이미지 주소 |
| is_public | BOOLEAN | N | 기본 `FALSE`. 공개된 과정만 목록에 노출 |

- 상세 페이지 내용은 화면(U-03)이 하이라이트·도구·커리큘럼을 항목별 카드로 그리므로 JSON 배열 컬럼으로 둔다. (2026-12-02, 처음엔 마크다운 텍스트였음)
  항목을 따로 검색·집계할 일이 없어서 별도 테이블로 나누지 않는다. 필요해지면 그때 검토한다.

### 1.3 cohort (기수)

| 컬럼 | 타입 | NULL | 설명 |
| --- | --- | --- | --- |
| id | BIGINT AUTO_INCREMENT | N | PK |
| course_id | BIGINT | N | FK → course. `fk_cohort_course` |
| generation | INT | N | 기수 번호 (12기 → `12`) |
| recruit_start_at | DATETIME | N | 모집 시작 |
| recruit_end_at | DATETIME | N | 모집 마감 |
| start_date | DATE | N | 개강일 |
| end_date | DATE | N | 종강일 |
| capacity | INT | N | 정원 |
| min_capacity | INT | N | 최소 개강 인원. 모집 마감 후 확정 인원이 이보다 적으면 폐강 배치가 `CANCELED`로 바꾼다 (FR-EXT-04) |
| reserved_count | INT | N | 기본 `0`. 선점 중 + 결제 완료된 자리 수 (`db-design.md` 8장 참고) |
| price | BIGINT | N | 정가 (원) |
| early_bird_price | BIGINT | Y | 얼리버드 가격 (원, FR-EXT-02). 없으면 NULL (2026-12-07) |
| early_bird_end_at | DATETIME | Y | 얼리버드 마감 시각. 이 시각 전에 결제를 시작하면 얼리버드 가격. `early_bird_price`와 함께 NULL이거나 함께 값이 있다 |
| status | VARCHAR(30) | N | 기본 `SCHEDULED`. `SCHEDULED` / `RECRUITING` / `CLOSED` / `IN_PROGRESS` / `FINISHED` / `CANCELED` |

- 국비/자비 구분 컬럼(funding_type)은 두지 않는다. 커리어핏의 모든 과정은 국비지원(내일배움카드) 과정이다. (2026-12-02)
- 유니크: `uk_cohort_course_id_generation (course_id, generation)`
- CHECK:
  - `0 <= reserved_count <= capacity`: 원자적 UPDATE가 뚫려도 DB가 마지막으로 막는다
  - `0 < min_capacity <= capacity`
  - `recruit_start_at < recruit_end_at`, `start_date <= end_date`
  - `price >= 0`
  - `(early_bird_price IS NULL) = (early_bird_end_at IS NULL)`, `0 < early_bird_price < price`, `early_bird_end_at > recruit_start_at`
- 얼리버드는 기수당 한 구간만 둔다. 요구사항 초안의 `price_policy` 테이블(여러 가격 구간)은 만들지 않는다 (2026-12-07)

### 1.4 application (지원서)

| 컬럼 | 타입 | NULL | 설명 |
| --- | --- | --- | --- |
| id | BIGINT AUTO_INCREMENT | N | PK |
| member_id | BIGINT | N | FK → member. `fk_application_member` |
| cohort_id | BIGINT | N | FK → cohort. `fk_application_cohort` |
| status | VARCHAR(30) | N | 기본 `SUBMITTED`. 상태 머신은 `REQUIREMENTS.md` 5장 |
| answers | JSON | N | 공통 고정 질문의 답변. 예: `{"motivation": "...", "experience": "..."}`. 질문 목록은 화면 설계(U-05)에서 확정 |
| payment_due_at | DATETIME | Y | 결제 기한. 합격 시 설정 (기본 72시간 뒤) |
| payment_reminder_sent_at | DATETIME | Y | "결제 기한 24시간 전" 메일을 보낸 시각. 값이 있으면 다시 보내지 않는다 |
| reviewed_at | DATETIME | Y | 합격·불합격 처리 시각 |

- 지원 시각은 `created_at`을 쓴다. (요구사항 초안의 `applied_at`)
- 유니크: `uk_application_member_id_cohort_id (member_id, cohort_id)`
  - 취소(CANCELED)한 기수에도 다시 지원할 수 없다. "같은 기수에 한 번만 지원" 규칙의 의도된 결과다.
- 인덱스:
  - `idx_application_cohort_id_status (cohort_id, status)`: 관리자 기수별 지원자 목록
  - `idx_application_status_payment_due_at (status, payment_due_at)`: 결제 기한 만료·안내 메일 스케줄러

### 1.5 payment (결제)

지원서 하나에 결제 시도가 여러 번 있을 수 있다. 시도마다 새 행과 새 `order_id`를 만든다.

| 컬럼 | 타입 | NULL | 설명 |
| --- | --- | --- | --- |
| id | BIGINT AUTO_INCREMENT | N | PK |
| application_id | BIGINT | N | FK → application. `fk_payment_application` |
| order_id | VARCHAR(64) | N | 서버가 만든 주문 번호. PG에 전달. `uk_payment_order_id` |
| payment_key | VARCHAR(200) | Y | PG가 승인 시 돌려주는 결제 키. 승인 전에는 NULL. `uk_payment_payment_key` |
| amount | BIGINT | N | 결제 준비 시 서버가 저장한 금액. 승인 요청 금액과 대조한다 |
| method | VARCHAR(30) | Y | 결제 수단 (승인 후 기록) |
| status | VARCHAR(30) | N | 기본 `READY`. `READY` / `DONE` / `PARTIAL_CANCELED` / `CANCELED` / `FAILED` / `EXPIRED` |
| reserved_until | DATETIME | N | 자리 선점 만료 시각 (준비 시각 + 10분) |
| approved_at | DATETIME | Y | 승인 시각 |
| fail_reason | VARCHAR(255) | Y | 실패 사유 (PG 오류 메시지 등) |
| coupon_id | BIGINT | Y | 이 결제에 쓴 쿠폰. FK → coupon. `fk_payment_coupon` (2026-12-07) |
| coupon_discount | BIGINT | N | 기본 `0`. 쿠폰 할인 금액. `amount`는 이 할인을 뺀 최종 금액이다 |

- 결제 준비 시각은 `created_at`을 쓴다.
- `EXPIRED`: 10분 안에 승인되지 않아 선점이 풀린 결제. 요구사항 초안의 상태 목록에 추가했다.
- 인덱스: `idx_payment_status_reserved_until (status, reserved_until)`: 선점 만료 스케줄러
- CHECK: `amount > 0`

### 1.6 refund (환불)

| 컬럼 | 타입 | NULL | 설명 |
| --- | --- | --- | --- |
| id | BIGINT AUTO_INCREMENT | N | PK |
| payment_id | BIGINT | N | FK → payment. `fk_refund_payment` |
| amount | BIGINT | N | `RefundPolicy`가 계산한 환불액 |
| reason | VARCHAR(255) | N | 환불 사유 |
| status | VARCHAR(30) | N | 기본 `REQUESTED`. `REQUESTED` / `DONE` / `FAILED` |
| retry_count | INT | N | 기본 `0`. 다시 시도한 횟수 (FR-RFD-05). `FAILED`이고 3 미만이면 `updated_at` + 5분 뒤 자동으로 다시 시도하고, 3이면 관리자 "처리 필요" |
| refunded_at | DATETIME | Y | 환불 완료 시각 |

- 환불 요청 시각은 `created_at`을 쓴다. (요구사항 초안의 `requested_at`)
- CHECK: `amount > 0`

### 1.7 login_session (로그인 세션)

세션 방식 인증용 테이블. 흐름과 보안 규칙은 [`backend-design.md`](backend-design.md) 3장을 따른다.
2차의 설명회 예약(`session_reservation`)과 헷갈리지 않도록 이름에 `login_`을 붙였다.

| 컬럼 | 타입 | NULL | 설명 |
| --- | --- | --- | --- |
| id | BIGINT AUTO_INCREMENT | N | PK |
| member_id | BIGINT | N | FK → member. `fk_login_session_member` |
| token_hash | CHAR(64) | N | 세션 토큰의 SHA-256 해시(16진수 64자). 토큰 원문은 저장하지 않는다. `uk_login_session_token_hash` |
| expires_at | DATETIME | N | 만료 시각 (로그인 + 7일) |

- 로그인 시각은 `created_at`을 쓴다.
- 로그아웃하면 행을 지운다. 만료된 행은 스케줄러가 지운다.
- 인덱스: `idx_login_session_expires_at (expires_at)`: 만료 세션 정리

## 2. 2차 테이블

지금은 메모리 저장소로 구현했고(2026-12-07), DB를 붙일 때 아래대로 만든다. 나머지 후보(설명회, 사전 알림)는 `REQUIREMENTS.md` 8.2를 참고한다.

### 2.1 coupon (쿠폰, FR-EXT-03)

| 컬럼 | 타입 | NULL | 설명 |
| --- | --- | --- | --- |
| id | BIGINT AUTO_INCREMENT | N | PK |
| code | VARCHAR(20) | N | 회원이 입력하는 코드. 대문자로 저장. `uk_coupon_code` |
| name | VARCHAR(50) | N | 쿠폰 이름 |
| discount_type | VARCHAR(10) | N | `FIXED`(정액) / `RATE`(정률) |
| discount_value | BIGINT | N | 정액이면 원, 정률이면 % (1~99) |
| valid_from | DATETIME | N | 사용 시작 (포함) |
| valid_until | DATETIME | N | 사용 마감 (포함) |
| total_quantity | INT | N | 모든 회원을 합쳐 쓸 수 있는 수 |
| is_active | BOOLEAN | N | 기본 `TRUE`. 관리자가 사용 중지하면 `FALSE` |

- 수정 API는 없다. 이미 쓰인 쿠폰의 할인 값이 바뀌지 않게 하기 위해서다 (사용 중지만 가능)
- CHECK: `valid_from < valid_until`, `total_quantity >= 1`, 정률이면 `discount_value BETWEEN 1 AND 99`, 정액이면 `discount_value >= 1`

### 2.2 member_coupon (쿠폰 사용 기록)

| 컬럼 | 타입 | NULL | 설명 |
| --- | --- | --- | --- |
| id | BIGINT AUTO_INCREMENT | N | PK |
| coupon_id | BIGINT | N | FK → coupon. `fk_member_coupon_coupon` |
| member_id | BIGINT | N | FK → member. `fk_member_coupon_member` |
| payment_id | BIGINT | N | FK → payment. 쿠폰을 쓴 결제. `fk_member_coupon_payment` |
| used_at | DATETIME | N | 사용 시각 (결제 승인 직전) |
| restored_at | DATETIME | Y | 복원 시각 (승인 실패, 전액 환불). 사용 중이면 NULL |

- 1인 1회와 총 수량은 **복원되지 않은 기록**(`restored_at IS NULL`)만 센다. 그래서 복원된 회원은 다시 쓸 수 있다
- 복원된 기록이 남아 같은 (coupon_id, member_id)가 여러 행일 수 있으므로 유니크 제약 대신, 사용 기록을 남길 때 쿠폰 행을 잠그고(`SELECT ... FOR UPDATE`) 센 뒤 INSERT 한다. 지금 메모리 저장소는 `synchronized`로 검사와 저장을 한 번에 한다
- 인덱스: `idx_member_coupon_coupon_member (coupon_id, member_id)`, `idx_member_coupon_payment (payment_id)`
