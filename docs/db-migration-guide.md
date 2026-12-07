# DB 연결 안내서 (메모리 저장소 → MySQL)

이 프로젝트는 DB 없이 메모리 저장소(`InMemory...Repository`)로 완성했다 (2026-12-04 결정).
이 문서는 DB 수업을 들은 뒤 **혼자서** MySQL을 붙일 수 있도록 순서대로 정리한 안내서다. (2026-12-07 작성)

- 설계 기준: [`db-design.md`](db-design.md) (규칙), [`erd.md`](erd.md) (테이블·컬럼)
- 이 문서와 두 문서가 다르면 **이 문서를 따른다.** 다른 점은 [10장](#10-기존-문서와-달라진-점)에 모아 두었다.

---

## 0. 먼저 읽기

### 0.1 전체 그림

```
지금:   서비스 ──▶ MemberRepository(인터페이스) ──▶ InMemoryMemberRepository (HashMap)
바꾼 뒤: 서비스 ──▶ MemberRepository(인터페이스) ──▶ JdbcMemberRepository ──▶ MySQL
```

서비스(`MemberService`, `PaymentService` 등)는 인터페이스만 알고 있어서 **서비스 코드는 거의 고치지 않는다.**
할 일은 크게 세 가지다.

1. MySQL에 테이블을 만든다 (Flyway 마이그레이션 SQL)
2. 저장소 인터페이스 8개를 JDBC로 구현한다 (`Jdbc...Repository`)
3. `Application.java`에서 메모리 구현 대신 JDBC 구현을 끼운다

### 0.2 이 안내서의 원칙

- **한 번에 하나씩.** 저장소 하나를 바꾸고 → 테스트하고 → 커밋한다. 한꺼번에 바꾸면 어디서 틀렸는지 찾기 어렵다.
- **환경 변수 `DB_URL`이 없으면 지금처럼 메모리 저장소로 돈다.** 그래서 작업 중에도 기존 테스트 294개와 배포 사이트가 그대로 동작한다.
- **메모리 저장소 클래스는 지우지 않는다.** 서비스 단위 테스트가 계속 쓴다.

### 0.3 단계와 예상 시간

| 단계 | 내용 | 난이도 | 예상 |
| --- | --- | --- | --- |
| 1 | 로컬 MySQL 준비 | 쉬움 | 1~2시간 |
| 2 | 라이브러리 추가, 테이블 만들기 (Flyway) | 쉬움 | 1~2시간 |
| 3 | DB 연결 코드, `Application` 연결 구조 | 보통 | 2~3시간 |
| 4 | 첫 저장소: 회원 (`JdbcMemberRepository`) + 테스트 | 보통 | 반나절 |
| 5 | 나머지 저장소 7개 | 보통~어려움 | 3~5일 |
| 6 | 시작 데이터가 두 번 들어가지 않게 | 쉬움 | 1시간 |
| 7 | 운영 DB와 Render 배포 | 보통 | 반나절 |
| 8 | (심화) 트랜잭션 | 어려움 | 선택 |

막히면 [9장 자주 하는 실수](#9-자주-하는-실수와-해결)를 먼저 본다.

---

## 1. 로컬 MySQL 준비

이 컴퓨터에는 **MySQL Server 8.4가 Windows 서비스로 설치돼 있다** (포트 3306). Docker는 없다.
그래서 Docker 대신 설치된 MySQL을 쓴다.

### 1.1 root 비밀번호

root 비밀번호를 모르면 MySQL 공식 문서의 "Resetting the Root Password: Windows Systems"를 따라 재설정한다.
**비밀번호는 어디에도 붙여 넣지 말고(채팅, 코드, 커밋) 본인만 안다.**

### 1.2 DB와 사용자 만들기

MySQL Workbench나 `mysql -u root -p`로 root 접속한 뒤 실행한다. `비밀번호`는 직접 정한다.

```sql
-- 개발용 DB와 테스트용 DB를 따로 만든다. 테스트는 테이블을 비우므로 개발 데이터와 섞이면 안 된다.
CREATE DATABASE bootcamp      CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE bootcamp_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- 앱이 쓸 사용자. root를 앱에 쓰지 않는다.
CREATE USER 'bootcamp'@'localhost' IDENTIFIED BY '비밀번호';
GRANT ALL PRIVILEGES ON bootcamp.*      TO 'bootcamp'@'localhost';
GRANT ALL PRIVILEGES ON bootcamp_test.* TO 'bootcamp'@'localhost';
```

확인: `mysql -u bootcamp -p bootcamp`로 접속되면 성공이다.

### 1.3 `.env`에 접속 정보 넣기

저장소 루트의 `.env`(커밋되지 않는 파일)에 추가한다.

```properties
DB_URL=jdbc:mysql://localhost:3306/bootcamp?connectionTimeZone=Asia/Seoul&allowPublicKeyRetrieval=true&useSSL=false
DB_USERNAME=bootcamp
DB_PASSWORD=비밀번호

# 저장소 테스트용 (6.4절). 개발 DB와 다른 DB를 가리켜야 한다.
TEST_DB_URL=jdbc:mysql://localhost:3306/bootcamp_test?connectionTimeZone=Asia/Seoul&allowPublicKeyRetrieval=true&useSSL=false
```

- `allowPublicKeyRetrieval=true&useSSL=false`는 **내 컴퓨터 안에서만** 쓴다. 운영 DB에는 쓰지 않는다 (7장).
- `.env.example`에는 이름만 적고 값은 비워서 커밋한다.

```properties
# DB 접속 정보. DB_URL이 없으면 메모리 저장소로 실행한다.
DB_URL=
DB_USERNAME=
DB_PASSWORD=
TEST_DB_URL=
```

> **비밀 값 정리:** 진짜 값은 로컬 `.env`와 Render 대시보드(Environment)에만 둔다.
> GitHub Actions는 DB 없이 테스트를 돌리므로(6.4절) **GitHub Secrets에는 넣을 필요가 없다.**

---

## 2. 라이브러리와 테이블

### 2.1 라이브러리 추가

`backend/build.gradle.kts`의 `dependencies`에 추가한다. (버전은 2026-12-07 기준 최신)

```kotlin
    // DB
    implementation("com.mysql:mysql-connector-j:26.10.0")   // MySQL 드라이버
    implementation("com.zaxxer:HikariCP:7.1.0")             // 커넥션 풀
    implementation("org.flywaydb:flyway-core:13.13.0")      // 마이그레이션
    implementation("org.flywaydb:flyway-mysql:13.13.0")     // Flyway의 MySQL 지원 (따로 넣어야 한다)
```

버전이 나중에 맞지 않으면 https://central.sonatype.com 에서 이름으로 검색해 최신 버전을 쓴다.
`./gradlew build`가 성공하면 다음으로 간다.

### 2.2 테스트도 `.env`를 읽게 하기

지금 `build.gradle.kts`는 `./gradlew run`만 `.env`를 읽는다. 저장소 테스트가 `TEST_DB_URL`을 읽을 수 있게 `test`에도 넣는다.
기존 `tasks.named<JavaExec>("run") { ... }` 블록을 아래로 바꾼다.

```kotlin
// 저장소 루트의 .env를 읽어 환경 변수로 넘긴다 (run, test 둘 다).
fun envFromDotEnv(): Map<String, String> {
    val envFile = rootDir.resolve("../.env")
    if (!envFile.exists()) return emptyMap()
    return envFile.readLines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
        .map { it.split("=", limit = 2).map(String::trim) }
        .filter { (key, value) -> value.isNotEmpty() && System.getenv(key) == null }
        .associate { (key, value) -> key to value }
}

tasks.named<JavaExec>("run") {
    environment(envFromDotEnv())
}

tasks.test {
    useJUnitPlatform()
    environment(envFromDotEnv())
}
```

(아래쪽에 원래 있던 `tasks.test { useJUnitPlatform() }`는 지운다. 두 번 쓰지 않는다.)

### 2.3 마이그레이션 파일 위치

SQL 파일은 **`backend/src/main/resources/db/migration/`** 에 둔다.

- 이렇게 하면 빌드 결과물(jar)에 저절로 들어가서, Docker 이미지(Render)에도 그대로 들어간다.
- `db-design.md`는 저장소 루트의 `db/`를 말했지만, Render의 Docker 빌드는 `backend/` 폴더만 보기 때문에 루트 `db/`는 이미지에 들어가지 않는다. 그래서 위치를 바꾼다. 비어 있는 루트 `db/` 폴더는 지워도 된다.

### 2.4 `V1__create_tables.sql`

`backend/src/main/resources/db/migration/V1__create_tables.sql`을 만들고 아래를 그대로 넣는다.
[`erd.md`](erd.md)의 테이블을 그대로 옮긴 것이다. 공통 컬럼(`created_at`, `updated_at`)은 앱이 서울 시각을 넣는다.

```sql
-- 1차 + 2차(쿠폰) 테이블. erd.md 기준 (2026-12-07)
-- 이 파일은 한 번 실행되면 절대 고치지 않는다. 바꿀 것이 생기면 V2__...sql을 새로 만든다.

CREATE TABLE member (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    login_id       VARCHAR(20)  NOT NULL,
    email          VARCHAR(255) NOT NULL,
    password_hash  VARCHAR(60)  NOT NULL,
    name           VARCHAR(50)  NOT NULL,
    phone          VARCHAR(20)  NOT NULL,
    zip_code       VARCHAR(10)  NOT NULL,
    address        VARCHAR(255) NOT NULL,
    address_detail VARCHAR(255) NULL,
    role           VARCHAR(30)  NOT NULL,
    created_at     DATETIME     NOT NULL,
    updated_at     DATETIME     NOT NULL,
    CONSTRAINT uk_member_login_id UNIQUE (login_id),
    CONSTRAINT uk_member_email UNIQUE (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE login_session (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id  BIGINT   NOT NULL,
    token_hash CHAR(64) NOT NULL,
    expires_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uk_login_session_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_login_session_member FOREIGN KEY (member_id) REFERENCES member (id),
    INDEX idx_login_session_expires_at (expires_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE course (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    title           VARCHAR(100) NOT NULL,
    category        VARCHAR(30)  NOT NULL,
    summary         VARCHAR(255) NOT NULL,
    lead            VARCHAR(500) NOT NULL,
    description     TEXT         NOT NULL,
    highlights      JSON         NOT NULL,
    tools           JSON         NOT NULL,
    curriculum      JSON         NOT NULL,
    target_audience TEXT         NOT NULL,
    faq             JSON         NOT NULL,
    thumbnail_url   VARCHAR(500) NULL,
    is_public       BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      DATETIME     NOT NULL,
    updated_at      DATETIME     NOT NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE cohort (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id         BIGINT      NOT NULL,
    generation        INT         NOT NULL,
    recruit_start_at  DATETIME    NOT NULL,
    recruit_end_at    DATETIME    NOT NULL,
    start_date        DATE        NOT NULL,
    end_date          DATE        NOT NULL,
    capacity          INT         NOT NULL,
    min_capacity      INT         NOT NULL,
    reserved_count    INT         NOT NULL DEFAULT 0,
    price             BIGINT      NOT NULL,
    early_bird_price  BIGINT      NULL,
    early_bird_end_at DATETIME    NULL,
    status            VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED',
    created_at        DATETIME    NOT NULL,
    updated_at        DATETIME    NOT NULL,
    CONSTRAINT uk_cohort_course_id_generation UNIQUE (course_id, generation),
    CONSTRAINT fk_cohort_course FOREIGN KEY (course_id) REFERENCES course (id),
    CONSTRAINT ck_cohort_reserved_count CHECK (reserved_count >= 0 AND reserved_count <= capacity),
    CONSTRAINT ck_cohort_min_capacity CHECK (min_capacity > 0 AND min_capacity <= capacity),
    CONSTRAINT ck_cohort_recruit_period CHECK (recruit_start_at < recruit_end_at),
    CONSTRAINT ck_cohort_period CHECK (start_date <= end_date),
    CONSTRAINT ck_cohort_price CHECK (price >= 0),
    CONSTRAINT ck_cohort_early_bird_pair CHECK ((early_bird_price IS NULL) = (early_bird_end_at IS NULL)),
    CONSTRAINT ck_cohort_early_bird_price CHECK (early_bird_price > 0 AND early_bird_price < price),
    CONSTRAINT ck_cohort_early_bird_end CHECK (early_bird_end_at > recruit_start_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE application (
    id                       BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id                BIGINT      NOT NULL,
    cohort_id                BIGINT      NOT NULL,
    status                   VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED',
    answers                  JSON        NOT NULL,
    payment_due_at           DATETIME    NULL,
    payment_reminder_sent_at DATETIME    NULL,
    reviewed_at              DATETIME    NULL,
    created_at               DATETIME    NOT NULL,
    updated_at               DATETIME    NOT NULL,
    CONSTRAINT uk_application_member_id_cohort_id UNIQUE (member_id, cohort_id),
    CONSTRAINT fk_application_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_application_cohort FOREIGN KEY (cohort_id) REFERENCES cohort (id),
    INDEX idx_application_cohort_id_status (cohort_id, status),
    INDEX idx_application_status_payment_due_at (status, payment_due_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE coupon (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    code           VARCHAR(20) NOT NULL,
    name           VARCHAR(50) NOT NULL,
    discount_type  VARCHAR(10) NOT NULL,
    discount_value BIGINT      NOT NULL,
    valid_from     DATETIME    NOT NULL,
    valid_until    DATETIME    NOT NULL,
    total_quantity INT         NOT NULL,
    is_active      BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at     DATETIME    NOT NULL,
    updated_at     DATETIME    NOT NULL,
    CONSTRAINT uk_coupon_code UNIQUE (code),
    CONSTRAINT ck_coupon_period CHECK (valid_from < valid_until),
    CONSTRAINT ck_coupon_quantity CHECK (total_quantity >= 1),
    CONSTRAINT ck_coupon_discount CHECK (
        (discount_type = 'RATE' AND discount_value BETWEEN 1 AND 99)
        OR (discount_type = 'FIXED' AND discount_value >= 1))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE payment (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id  BIGINT       NOT NULL,
    order_id        VARCHAR(64)  NOT NULL,
    payment_key     VARCHAR(200) NULL,
    amount          BIGINT       NOT NULL,
    method          VARCHAR(30)  NULL,
    status          VARCHAR(30)  NOT NULL DEFAULT 'READY',
    reserved_until  DATETIME     NOT NULL,
    approved_at     DATETIME     NULL,
    fail_reason     VARCHAR(255) NULL,
    coupon_id       BIGINT       NULL,
    coupon_discount BIGINT       NOT NULL DEFAULT 0,
    created_at      DATETIME     NOT NULL,
    updated_at      DATETIME     NOT NULL,
    CONSTRAINT uk_payment_order_id UNIQUE (order_id),
    CONSTRAINT uk_payment_payment_key UNIQUE (payment_key),
    CONSTRAINT fk_payment_application FOREIGN KEY (application_id) REFERENCES application (id),
    CONSTRAINT fk_payment_coupon FOREIGN KEY (coupon_id) REFERENCES coupon (id),
    CONSTRAINT ck_payment_amount CHECK (amount > 0),
    INDEX idx_payment_status_reserved_until (status, reserved_until)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE refund (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_id  BIGINT       NOT NULL,
    amount      BIGINT       NOT NULL,
    reason      VARCHAR(255) NOT NULL,
    status      VARCHAR(30)  NOT NULL DEFAULT 'REQUESTED',
    retry_count INT          NOT NULL DEFAULT 0,
    refunded_at DATETIME     NULL,
    created_at  DATETIME     NOT NULL,
    updated_at  DATETIME     NOT NULL,
    CONSTRAINT fk_refund_payment FOREIGN KEY (payment_id) REFERENCES payment (id),
    CONSTRAINT ck_refund_amount CHECK (amount > 0),
    INDEX idx_refund_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE member_coupon (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    coupon_id   BIGINT   NOT NULL,
    member_id   BIGINT   NOT NULL,
    payment_id  BIGINT   NOT NULL,
    used_at     DATETIME NOT NULL,
    restored_at DATETIME NULL,
    created_at  DATETIME NOT NULL,
    updated_at  DATETIME NOT NULL,
    CONSTRAINT fk_member_coupon_coupon FOREIGN KEY (coupon_id) REFERENCES coupon (id),
    CONSTRAINT fk_member_coupon_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_member_coupon_payment FOREIGN KEY (payment_id) REFERENCES payment (id),
    INDEX idx_member_coupon_coupon_member (coupon_id, member_id),
    INDEX idx_member_coupon_payment (payment_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
```

이 파일은 3장에서 서버가 시작될 때 Flyway가 실행한다. 실행되면 DB에 `flyway_schema_history` 테이블이 생기고 "V1 실행함"이 기록된다.

---

## 3. DB 연결 코드

### 3.1 `Database` 클래스 (연결 + 마이그레이션)

`backend/src/main/java/com/careerfit/global/db/Database.java`

```java
package com.careerfit.global.db;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;

/** DB 연결(커넥션 풀)과 테이블 만들기(Flyway). 서버가 시작할 때 한 번 부른다. */
public final class Database {

    private Database() {
    }

    /** 커넥션 풀. 요청마다 연결을 새로 만들지 않고 미리 만들어 둔 연결을 빌려 쓴다. */
    public static HikariDataSource connect(String url, String username, String password) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        // Render 무료 요금제는 메모리가 512MB라 연결을 많이 만들지 않는다.
        config.setMaximumPoolSize(5);
        return new HikariDataSource(config);
    }

    /** 아직 실행하지 않은 마이그레이션 파일(db/migration/V*.sql)을 번호 순서대로 실행한다. */
    public static void migrate(DataSource dataSource) {
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }
}
```

### 3.2 설정 읽기

`AppConfig`는 테스트 여러 곳에서 쓰므로 건드리지 않고, DB 설정은 따로 읽는다.
`backend/src/main/java/com/careerfit/global/config/DatabaseConfig.java`

```java
package com.careerfit.global.config;

/** DB 접속 정보. DB_URL이 없으면 null을 돌려주고, 그러면 서버는 메모리 저장소로 돈다. */
public record DatabaseConfig(String url, String username, String password) {

    public static DatabaseConfig fromEnv() {
        String url = System.getenv("DB_URL");
        if (url == null || url.isBlank()) {
            return null;
        }
        return new DatabaseConfig(url, System.getenv("DB_USERNAME"), System.getenv("DB_PASSWORD"));
    }

    /** 비밀번호가 로그에 찍히지 않게 가린다. */
    @Override
    public String toString() {
        return "DatabaseConfig[url=" + url + ", username=" + username + ", password=(가림)]";
    }
}
```

### 3.3 `Application`에서 저장소를 고를 수 있게 하기

지금 `Application.start(...)`는 안에서 `new InMemory...Repository()`를 직접 만든다.
저장소 8개를 한 묶음(`Repositories`)으로 만들어, **메모리 묶음과 JDBC 묶음 중 하나를 넘기게** 바꾼다.

`backend/src/main/java/com/careerfit/Repositories.java`

```java
package com.careerfit;

// import 생략: 각 저장소 인터페이스와 구현 클래스

/** 서버가 쓰는 저장소 묶음. 메모리 구현과 JDBC 구현 중 하나를 고른다. */
public record Repositories(
        MemberRepository members,
        LoginSessionRepository sessions,
        CourseRepository courses,
        CohortRepository cohorts,
        ApplicationRepository applications,
        PaymentRepository payments,
        RefundRepository refunds,
        CouponRepository coupons
) {

    /** 지금까지처럼 메모리 저장소 (테스트, DB_URL이 없을 때) */
    public static Repositories inMemory() {
        return new Repositories(new InMemoryMemberRepository(), new InMemoryLoginSessionRepository(),
                new InMemoryCourseRepository(), new InMemoryCohortRepository(), new InMemoryApplicationRepository(),
                new InMemoryPaymentRepository(), new InMemoryRefundRepository(), new InMemoryCouponRepository());
    }

    /**
     * MySQL 저장소. 아직 JDBC로 바꾸지 않은 저장소는 메모리 구현을 그대로 둔다.
     * 하나씩 바꿀 때마다 이 메서드의 해당 줄만 Jdbc...로 바꾼다.
     */
    public static Repositories jdbc(DataSource dataSource, Clock clock) {
        return new Repositories(
                new JdbcMemberRepository(dataSource),          // 4장에서 만든다
                new InMemoryLoginSessionRepository(),          // 5장에서 차례로 바꾼다
                new InMemoryCourseRepository(),
                new InMemoryCohortRepository(),
                new InMemoryApplicationRepository(),
                new InMemoryPaymentRepository(),
                new InMemoryRefundRepository(),
                new InMemoryCouponRepository());
    }
}
```

> 주의: 일부만 JDBC이고 나머지가 메모리인 동안에는 서버를 재시작하면 메모리 쪽 데이터만 사라진다.
> 예를 들어 회원은 남고 지원서는 사라진다. 작업 중에는 괜찮지만, **배포는 8개를 모두 바꾼 뒤에** 한다 (7장).

`Application.java`에서 바꿀 곳:

1. 지금 `start(config, clock, passwordHasher, paymentGateway)` 안의 저장소 8줄(`new InMemory...`)을 지우고,
   맨 끝 인자로 `Repositories repositories`를 받는 메서드를 새로 만든다. 안에서는 `repositories.members()`처럼 꺼내 쓴다.
2. 기존 `start(...)` 메서드들은 새 메서드에 `Repositories.inMemory()`를 넘기게 한다.
   **그러면 테스트 코드는 하나도 고치지 않아도 된다.**
3. `main`에서만 DB를 고른다.

```java
public static void main(String[] args) throws IOException {
    AppConfig config = AppConfig.fromEnv();
    Clock clock = Clocks.seoul();
    DatabaseConfig db = DatabaseConfig.fromEnv();
    Repositories repositories;
    if (db == null) {
        log.info("DB_URL이 없어 메모리 저장소로 실행");
        repositories = Repositories.inMemory();
    } else {
        HikariDataSource dataSource = Database.connect(db.url(), db.username(), db.password());
        Database.migrate(dataSource);
        repositories = Repositories.jdbc(dataSource, clock);
    }
    ApiServer server = start(config, clock, new BcryptPasswordHasher(BcryptPasswordHasher.DEFAULT_COST),
            paymentGatewayFrom(config), repositories);
    Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
    log.info("서버 시작: http://localhost:{}", server.port());
}
```

확인: `./gradlew run`을 실행하고 MySQL Workbench에서 `bootcamp` DB를 보면 테이블 9개와 `flyway_schema_history`가 생겨 있어야 한다.
`./gradlew test`가 그대로 모두 통과해야 한다 (테스트는 아직 메모리 저장소를 쓴다).

---

## 4. 첫 저장소: 회원

회원 저장소 하나를 끝까지 해 보면 나머지는 같은 모양의 반복이다.

### 4.1 도메인에 `restore` 메서드 추가

도메인 클래스의 생성자는 `private`이다. DB에서 읽은 값으로 객체를 다시 만들려면 모든 값을 받는 메서드가 필요하다.
`Member.java`에 추가한다.

```java
/**
 * DB에서 읽은 값으로 회원을 다시 만든다. JDBC 저장소만 쓴다.
 * 새 회원은 signUp, 관리자는 admin으로 만들고, 이 메서드로 만들지 않는다.
 */
public static Member restore(long id, String loginId, String email, String passwordHash, String name,
                             String phone, String zipCode, String address, String addressDetail, Role role,
                             LocalDateTime createdAt, LocalDateTime updatedAt) {
    return new Member(id, loginId, email, passwordHash, name, phone, zipCode, address, addressDetail, role,
            createdAt, updatedAt);
}
```

다른 도메인(`LoginSession`, `Course`, `Cohort`, `CohortApplication`, `Payment`, `Refund`, `Coupon`)도
저장소를 바꿀 때 같은 방식으로 `restore`를 추가한다. (`MemberCoupon`은 `record`라서 필요 없다)

### 4.2 `JdbcMemberRepository`

`backend/src/main/java/com/careerfit/member/repository/JdbcMemberRepository.java`

```java
package com.careerfit.member.repository;

import com.careerfit.global.auth.Role;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.member.domain.Member;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Optional;
import javax.sql.DataSource;

/** 회원 저장소 (MySQL). SQL 값은 항상 ?로 넣고, 연결은 try-with-resources로 연다 (db-design.md 5장). */
public class JdbcMemberRepository implements MemberRepository {

    private static final String COLUMNS = "id, login_id, email, password_hash, name, phone, zip_code, address, "
            + "address_detail, role, created_at, updated_at";

    private final DataSource dataSource;

    public JdbcMemberRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Member save(Member member) {
        String sql = """
                INSERT INTO member (login_id, email, password_hash, name, phone, zip_code, address,
                                    address_detail, role, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, member.getLoginId());
            ps.setString(2, member.getEmail());
            ps.setString(3, member.getPasswordHash());
            ps.setString(4, member.getName());
            ps.setString(5, member.getPhone());
            ps.setString(6, member.getZipCode());
            ps.setString(7, member.getAddress());
            ps.setString(8, member.getAddressDetail());      // null이어도 된다
            ps.setString(9, member.getRole().name());         // enum은 이름(문자열)으로 저장
            ps.setObject(10, member.getCreatedAt());           // LocalDateTime은 setObject
            ps.setObject(11, member.getUpdatedAt());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {    // DB가 만든 id
                keys.next();
                return member.withId(keys.getLong(1));
            }
        } catch (SQLIntegrityConstraintViolationException e) {
            // 유니크 제약 위반: 어느 제약인지는 오류 메시지에 제약 이름이 들어 있다.
            if (e.getMessage().contains("uk_member_login_id")) {
                throw new BusinessException(ErrorCode.DUPLICATE_LOGIN_ID);
            }
            if (e.getMessage().contains("uk_member_email")) {
                throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
            }
            throw new IllegalStateException("회원 저장 실패", e);
        } catch (SQLException e) {
            throw new IllegalStateException("회원 저장 실패", e);
        }
    }

    @Override
    public Member update(Member member) {
        String sql = """
                UPDATE member SET name = ?, phone = ?, zip_code = ?, address = ?, address_detail = ?, updated_at = ?
                WHERE id = ?
                """;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, member.getName());
            ps.setString(2, member.getPhone());
            ps.setString(3, member.getZipCode());
            ps.setString(4, member.getAddress());
            ps.setString(5, member.getAddressDetail());
            ps.setObject(6, member.getUpdatedAt());
            ps.setLong(7, member.getId());
            if (ps.executeUpdate() == 0) {                     // 바뀐 행이 없다 = 없는 회원
                throw new BusinessException(ErrorCode.NOT_FOUND, "회원을 찾을 수 없습니다.");
            }
            return member;
        } catch (SQLException e) {
            throw new IllegalStateException("회원 수정 실패", e);
        }
    }

    @Override
    public Optional<Member> findById(long id) {
        return findOne("SELECT " + COLUMNS + " FROM member WHERE id = ?", id);
    }

    @Override
    public Optional<Member> findByLoginId(String loginId) {
        return findOne("SELECT " + COLUMNS + " FROM member WHERE login_id = ?", loginId);
    }

    @Override
    public boolean existsByLoginId(String loginId) {
        return findByLoginId(loginId).isPresent();
    }

    @Override
    public boolean existsByEmail(String email) {
        return findOne("SELECT " + COLUMNS + " FROM member WHERE email = ?", email).isPresent();
    }

    /** 한 행을 찾는 공통 코드. 값이 하나인 조회에 쓴다. */
    private Optional<Member> findOne(String sql, Object value) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, value);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(toMember(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("회원 조회 실패", e);
        }
    }

    /** 결과 한 행 → Member */
    private static Member toMember(ResultSet rs) throws SQLException {
        return Member.restore(
                rs.getLong("id"),
                rs.getString("login_id"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getString("name"),
                rs.getString("phone"),
                rs.getString("zip_code"),
                rs.getString("address"),
                rs.getString("address_detail"),
                Role.valueOf(rs.getString("role")),
                rs.getObject("created_at", LocalDateTime.class),
                rs.getObject("updated_at", LocalDateTime.class));
    }
}
```

`update`에서 무엇을 바꿀지는 메모리 구현이 아니라 **서비스가 무엇을 바꾸는지**를 보고 정한다.
회원은 내 정보 수정(`changeProfile`)으로 이름·연락처·주소만 바뀐다. 실제 메서드는 `Member.changeProfile`과 `MemberService`를 확인한다.

### 4.3 저장소 테스트

DB 테스트는 **`TEST_DB_URL`이 있을 때만** 돈다. 그래서 GitHub Actions(DB 없음)에서는 건너뛰고, 내 컴퓨터에서는 돈다.

공통 도우미 `backend/src/test/java/com/careerfit/support/TestDatabase.java`

```java
package com.careerfit.support;

import com.zaxxer.hikari.HikariDataSource;
import com.careerfit.global.db.Database;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;

/** 저장소 테스트용 DB (bootcamp_test). 테이블을 만들고, 테스트마다 비운다. */
public final class TestDatabase {

    private static HikariDataSource dataSource;

    private TestDatabase() {
    }

    public static synchronized DataSource get() {
        if (dataSource == null) {
            dataSource = Database.connect(System.getenv("TEST_DB_URL"), System.getenv("DB_USERNAME"),
                    System.getenv("DB_PASSWORD"));
            Database.migrate(dataSource);
        }
        return dataSource;
    }

    /** 모든 테이블을 비운다. 외래 키 때문에 자식 테이블부터 지운다. */
    public static void clear() {
        String[] tables = {"member_coupon", "refund", "payment", "coupon", "application", "cohort", "course",
                "login_session", "member"};
        try (Connection conn = get().getConnection(); Statement st = conn.createStatement()) {
            for (String table : tables) {
                st.executeUpdate("DELETE FROM " + table);   // 테이블 이름은 코드에 고정된 값이라 안전하다
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
```

`backend/src/test/java/com/careerfit/member/repository/JdbcMemberRepositoryTest.java`

```java
package com.careerfit.member.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.global.error.BusinessException;
import com.careerfit.member.domain.Member;
import com.careerfit.support.TestDatabase;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class JdbcMemberRepositoryTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 10, 0);
    private final JdbcMemberRepository repository = new JdbcMemberRepository(TestDatabase.get());

    @BeforeEach
    void setUp() {
        TestDatabase.clear();
    }

    private Member member(String loginId, String email) {
        return Member.signUp(loginId, email, "$2a$10$abcdefghijklmnopqrstuuJz9b5vVwq4o1Wc1fYgQ0rJ2W8a3Q0bK", "김서연",
                "01012345678", "06236", "서울시 강남구", null, NOW);
    }

    @Test
    void 저장하면_id가_붙고_다시_읽을_수_있다() {
        Member saved = repository.save(member("user01", "user01@example.com"));

        Member found = repository.findById(saved.getId()).orElseThrow();
        assertThat(found.getLoginId()).isEqualTo("user01");
        assertThat(found.getCreatedAt()).isEqualTo(NOW);
        assertThat(repository.existsByEmail("user01@example.com")).isTrue();
    }

    @Test
    void 같은_아이디는_DUPLICATE_LOGIN_ID() {
        repository.save(member("user01", "a@example.com"));

        assertThatThrownBy(() -> repository.save(member("user01", "b@example.com")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("아이디");
    }
}
```

`Member.signUp`의 실제 인자 순서는 `Member.java`에서 확인한다.
`./gradlew test`를 돌리고, 테스트 보고서(`backend/build/reports/tests/test/index.html`)에서 `JdbcMemberRepositoryTest`가 **건너뜀(skipped)이 아니라 통과**인지 본다.
건너뛰었다면 `.env`에 `TEST_DB_URL`이 없는 것이다.

### 4.4 끼우고 확인하고 커밋

1. `Repositories.jdbc(...)`에서 회원 줄이 `new JdbcMemberRepository(dataSource)`인지 확인한다.
2. `./gradlew run` → 프론트(`npm run dev`)에서 회원가입 → MySQL Workbench에서 `SELECT * FROM member;`로 행이 보이는지 확인한다.
3. 커밋: `feat: 회원 저장소를 MySQL로 (JdbcMemberRepository)`

---

## 5. 나머지 저장소

4장과 같은 순서(`restore` 추가 → `Jdbc...Repository` → 테스트 → `Repositories.jdbc`에 끼우기 → 커밋)로 하나씩 한다.
**아래 순서대로 한다.** 외래 키 때문에 앞의 테이블이 있어야 뒤의 테이블에 행을 넣을 수 있다.

| 순서 | 저장소 | 어려운 점 |
| --- | --- | --- |
| 1 | `LoginSessionRepository` | 거의 없음. 이걸 바꾸면 서버를 재시작해도 로그인이 유지된다 |
| 2 | `CourseRepository` | JSON 컬럼 (5.2) |
| 3 | `CohortRepository` | **정원 선점·반환** (5.3) |
| 4 | `ApplicationRepository` | JSON 컬럼, **상태 조건부 수정** (5.4) |
| 5 | `PaymentRepository` | 상태 조건부 수정 |
| 6 | `RefundRepository` | 거의 없음 |
| 7 | `CouponRepository` | **쿠폰 사용 기록을 한 번에** (5.5) |

### 5.1 공통 규칙

- 메서드마다 **메모리 구현을 먼저 읽고**, 같은 결과를 내는 SQL을 쓴다. 정렬 순서도 주석에 적힌 대로 맞춘다 (예: "최근 순" → `ORDER BY created_at DESC, id DESC`).
- 메모리 구현이 `BusinessException`을 던지는 곳은 JDBC 구현도 같은 예외를 던진다 (예: 중복 → `DUPLICATE_...`).
- `NULL`이 될 수 있는 숫자는 `rs.getObject("컬럼", Long.class)`로 읽는다. `rs.getLong`은 NULL을 `0`으로 바꿔 버린다.
- `NULL`이 될 수 있는 값을 넣을 때는 `ps.setObject(i, value)`를 쓴다 (null이면 NULL로 들어간다).
- `Cohort`, `Course`에는 `createdAt`, `updatedAt` 필드가 없다. 저장소가 `Clock`을 받아 `LocalDateTime.now(clock)`으로 넣는다 (`new JdbcCohortRepository(dataSource, clock)`).
- 컬럼 이름은 snake_case, Java는 camelCase다 (`reserved_count` ↔ `reservedCount`).

### 5.2 JSON 컬럼 (과정, 지원서)

`course.highlights`, `tools`, `curriculum`, `faq`, `application.answers`는 JSON이다. 이미 쓰고 있는 Jackson으로 바꾼다.

```java
private final ObjectMapper json = ObjectMappers.create();   // global/json/ObjectMappers

// 저장: 객체 → JSON 문자열
ps.setString(6, json.writeValueAsString(course.getHighlights()));

// 읽기: JSON 문자열 → 객체 (List<Highlight>처럼 제네릭은 TypeReference로)
List<Highlight> highlights = json.readValue(rs.getString("highlights"), new TypeReference<List<Highlight>>() {});
ApplicationAnswers answers = json.readValue(rs.getString("answers"), ApplicationAnswers.class);
```

`writeValueAsString`, `readValue`는 `JsonProcessingException`을 던지므로 `catch`에 추가하거나 `IllegalStateException`으로 감싼다.

### 5.3 기수: 정원 선점과 반환 (가장 중요)

메모리 구현은 `synchronized`로 "남은 자리 확인 + 1 증가"를 한 번에 한다. DB에서는 **UPDATE 한 문장**이 그 일을 한다 (CLAUDE.md 도메인 규칙 3).

```java
@Override
public boolean reserveSeat(long cohortId) {
    String sql = """
            UPDATE cohort SET reserved_count = reserved_count + 1, updated_at = ?
            WHERE id = ? AND reserved_count < capacity
            """;
    // ... ps.setObject(1, now()); ps.setLong(2, cohortId);
    return ps.executeUpdate() == 1;    // 1이면 선점 성공, 0이면 남은 자리 없음
}

@Override
public void releaseSeat(long cohortId) {
    String sql = """
            UPDATE cohort SET reserved_count = reserved_count - 1, updated_at = ?
            WHERE id = ? AND reserved_count > 0
            """;
    // executeUpdate()가 0이면 반환할 자리가 없다 = 계산이 틀린 것. 메모리 구현처럼 IllegalStateException을 던진다.
}

@Override
public boolean updateStatusIf(Cohort changed, CohortStatus expected) {
    // UPDATE cohort SET status = ?, updated_at = ? WHERE id = ? AND status = ?
    // → executeUpdate() == 1
}
```

**하지 말 것:** `SELECT`로 남은 자리를 읽고 → Java에서 비교하고 → `UPDATE`로 저장하기.
그 사이에 다른 요청이 끼어들어 정원을 넘는다. 반드시 위처럼 `WHERE` 조건이 들어간 UPDATE 한 문장으로 한다.

`update(Cohort)`는 관리자 수정이다. **`reserved_count`는 SET에 넣지 않는다** (인터페이스 주석: 자리는 선점·반환으로만 바뀐다).
읽을 때(`restore`)는 `reserved_count`와 `status`도 읽어서 넣어야 한다.

동시성 테스트: 정원 3인 기수에 스레드 10개가 동시에 `reserveSeat`를 부르면 `true`가 정확히 3개인지 확인한다.
`PaymentServiceTest`의 `여러_명이_동시에_결제를_시작해도_정원을_넘지_않는다`를 참고한다 (`ExecutorService` + `CountDownLatch`).

### 5.4 지원서·결제: 상태 조건부 수정

`updateIfStatus(application, expected)`는 "지금 상태가 expected일 때만 바꾼다"이다. 스케줄러와 사용자 요청이 동시에 같은 지원서를 바꿔도 한쪽만 성공하게 한다.

```sql
UPDATE application
SET status = ?, payment_due_at = ?, payment_reminder_sent_at = ?, reviewed_at = ?, updated_at = ?
WHERE id = ? AND status = ?     -- 마지막 ?에 expected.name()
```

`executeUpdate() == 1`이면 `true`. 결제(`payment`)도 같은 모양이다 (`status`, `payment_key`, `method`, `approved_at`, `fail_reason`, `updated_at`을 SET).
같은 회원이 같은 기수에 두 번 지원하면 `uk_application_member_id_cohort_id` 위반 → `DUPLICATE_APPLICATION`으로 바꾼다.

### 5.5 쿠폰: 사용 기록을 한 번에

`claim(coupon, memberId, paymentId, now)`는 "이미 쓰고 있지 않고, 총 수량이 남았으면 기록을 남긴다"를 **한 번에** 해야 한다.
마지막 한 장을 두 명이 동시에 쓰면 안 되기 때문이다. 여기는 SELECT와 INSERT 두 문장이 필요해서 **트랜잭션 + 행 잠금**을 쓴다.

```java
@Override
public boolean claim(Coupon coupon, long memberId, long paymentId, LocalDateTime now) {
    try (Connection conn = dataSource.getConnection()) {
        conn.setAutoCommit(false);                      // 트랜잭션 시작
        try {
            // 1) 쿠폰 행을 잠근다. 다른 요청은 이 트랜잭션이 끝날 때까지 여기서 기다린다.
            try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM coupon WHERE id = ? FOR UPDATE")) {
                ps.setLong(1, coupon.getId());
                ps.executeQuery().close();
            }
            // 2) 사용 중인 기록 수와 이 회원의 사용 여부를 센다 (restored_at IS NULL만)
            //    SELECT COUNT(*), SUM(member_id = ?) FROM member_coupon WHERE coupon_id = ? AND restored_at IS NULL
            // 3) 이미 썼거나 수량이 다 찼으면 conn.rollback(); return false;
            // 4) INSERT INTO member_coupon (coupon_id, member_id, payment_id, used_at, restored_at, created_at, updated_at)
            //    VALUES (?, ?, ?, ?, NULL, ?, ?)
            conn.commit();                              // 잠금이 풀린다
            return true;
        } catch (SQLException | RuntimeException e) {
            conn.rollback();
            throw e;
        }
    } catch (SQLException e) {
        throw new IllegalStateException("쿠폰 사용 기록 실패", e);
    }
}
```

테스트: `PaymentCouponTest`의 `여러_명이_동시에_마지막_쿠폰으로_승인해도_한_명만_쓴다`처럼, 수량 1인 쿠폰에 10명이 동시에 `claim`하면 `true`가 1개인지 확인한다.

### 5.6 한 저장소가 끝날 때마다

- [ ] 메모리 구현과 같은 결과를 내는가 (정렬, 예외, null 처리)
- [ ] 저장소 테스트가 **통과**(건너뜀 아님)했는가
- [ ] `./gradlew test` 전체가 통과하는가
- [ ] `Repositories.jdbc`에 끼우고 `./gradlew run`으로 화면에서 확인했는가
- [ ] 커밋했는가

---

## 6. 시작 데이터가 두 번 들어가지 않게

지금은 서버가 뜰 때마다 `SampleData`(과정 6개, 기수)와 `DemoData`(데모 계정 등)를 넣는다.
메모리 저장소는 재시작하면 비어서 괜찮았지만, **DB는 데이터가 남아 있어서 두 번째 시작부터 중복 오류가 난다.**

`Application.start`에서 이렇게 바꾼다.

```java
// DB가 비어 있을 때(과정이 하나도 없을 때)만 시작 데이터를 넣는다.
boolean emptyDatabase = courseRepository.findAll().isEmpty();
SampleData.SampleCohorts sampleCohorts = emptyDatabase ? SampleData.load(courseRepository, cohortRepository) : null;
// ...
if (config.demoData() && sampleCohorts != null) {
    DemoData.load(...);
}
```

알아 둘 점:

- 시연용 데이터는 "서버가 뜬 시각 기준"으로 만든다. DB에 한 번 넣으면 시간이 지나면서 데모 계정의 합격 지원서가 결제 기한(72시간)을 넘겨 `EXPIRED`가 된다.
  시연 데이터를 새로 만들고 싶으면 **테이블을 비우고 서버를 재시작**한다 (`TestDatabase.clear()`와 같은 순서로 DELETE).
- 운영(Render)에서 데모 계정이 필요 없으면 `DEMO_DATA=false`로 둔다.

---

## 7. 운영 DB와 Render 배포

**저장소 8개를 모두 JDBC로 바꾼 뒤에** 한다. 그 전에 배포하면 일부 데이터만 남아 꼬인다.

### 7.1 운영 MySQL 고르기

Render는 MySQL을 제공하지 않아서 외부 서비스를 쓴다. 후보(가입할 때 **무료 조건을 꼭 다시 확인**한다):

| 서비스 | 특징 |
| --- | --- |
| Aiven for MySQL (무료 플랜) | 진짜 MySQL이라 이 문서의 SQL이 그대로 돈다. **추천** |
| TiDB Cloud Serverless | MySQL과 호환되지만 같지는 않다. CHECK 제약 등이 다르게 동작할 수 있다 |

- 지역(region)은 Render 서비스와 가까운 곳을 고른다 (멀면 요청마다 느려진다).
- 무료 플랜의 용량·연결 수·잠들기 조건을 확인한다. 한도를 넘기면 정지될 수 있으니 [`deploy.md`](deploy.md)의 무료 요금제 주의와 함께 본다.

### 7.2 접속 정보 넣기

서비스가 알려 주는 호스트·포트·DB 이름·사용자·비밀번호로 URL을 만든다.

```
jdbc:mysql://호스트:포트/DB이름?connectionTimeZone=Asia/Seoul&sslMode=REQUIRED
```

- 운영에서는 `sslMode=REQUIRED`(암호화 연결)를 쓰고, 로컬용 `allowPublicKeyRetrieval=true&useSSL=false`는 쓰지 않는다.
- Render 대시보드 → 서비스 → **Environment**에 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`를 넣는다. **코드나 GitHub에는 넣지 않는다.**
- 저장하면 Render가 다시 배포한다. 로그에 Flyway가 V1을 실행했다는 줄이 보이면 성공이다.

### 7.3 배포 후 확인

- [ ] `https://careerfit-backend-kqt2.onrender.com/api/health` → `{"status":"ok"}`
- [ ] 회원가입 → 서버 재시작(Render "Manual Deploy" 또는 15분 잠들기 후) → **같은 계정으로 다시 로그인되는가** (DB가 붙었다는 증거)
- [ ] 지원 → 합격 → 결제 → 환불이 그대로 되는가
- [ ] `docs/deploy.md`의 "메모리 저장소라서 데이터가 사라진다" 부분을 고친다

---

## 8. (심화) 트랜잭션

여기까지 하면 서비스는 동작한다. 다만 **한 요청이 여러 테이블을 바꾸는 곳**은 아직 문장마다 따로 저장된다.

| 곳 | 함께 바뀌는 것 |
| --- | --- |
| 결제 승인 (`PaymentService.saveApproval`) | 결제 `DONE` + 지원서 `CONFIRMED` |
| 선점 만료 (`PaymentService.expireIfReady`) | 결제 `EXPIRED` + 기수 자리 -1 |
| 환불 완료 (`RefundService.completeRefund`) | 환불 `DONE` + 결제 `CANCELED` + 지원서 `REFUNDED` + 자리 -1 + 쿠폰 복원 |

지금 코드는 이런 곳에서 중간에 실패하면 되돌리기(보상 처리)를 하거나 "수동 확인 필요" 로그를 남기도록 만들어 두었다.
그래서 **트랜잭션 없이도 정상 흐름은 동작한다.** 서버가 두 문장 사이에서 죽는 드문 경우에만 어긋난다.

DB 수업에서 트랜잭션을 배운 뒤 하고 싶다면 이 방향을 추천한다.

1. `global/db/Transactions` 클래스: `inTransaction(() -> { ... })`가 연결 하나를 열어 `ThreadLocal`에 두고, 끝나면 `commit`, 예외면 `rollback`한다.
2. JDBC 저장소는 `dataSource.getConnection()` 대신 "지금 트랜잭션의 연결이 있으면 그것, 없으면 새 연결"을 쓴다.
3. 위 표의 서비스 메서드를 `inTransaction`으로 감싼다.

이렇게 하면 저장소 인터페이스와 테스트를 고치지 않아도 된다. (`db-design.md`가 말한 "메서드가 `Connection`을 인자로 받는" 방식은 인터페이스와 서비스, 테스트를 모두 고쳐야 해서 추천하지 않는다)

**지원서 잠금(`KeyedLocks`)은 그대로 둔다.** Render 무료 요금제는 서버가 한 대라서 메모리 잠금으로 충분하다.
서버를 여러 대로 늘릴 때는 `SELECT ... FROM application WHERE id = ? FOR UPDATE`로 바꿔야 한다 (`db-design.md` 8.3).

---

## 9. 자주 하는 실수와 해결

| 증상 | 원인과 해결 |
| --- | --- |
| `Public Key Retrieval is not allowed` | 로컬 URL에 `allowPublicKeyRetrieval=true&useSSL=false`를 붙인다 (로컬만) |
| `Access denied for user 'bootcamp'@'localhost'` | 비밀번호가 다르거나 `GRANT`를 안 했다. 1.2절을 다시 한다 |
| `Unknown database 'bootcamp_test'` | 1.2절의 `CREATE DATABASE`를 안 했다 |
| Flyway: `Validate failed: Migration checksum mismatch` | **이미 실행된 V1 파일을 고쳤다.** 고친 내용을 되돌리고, 바꿀 내용은 `V2__설명.sql`로 새로 만든다. 로컬에서만이라면 DB를 지우고(`DROP DATABASE` → 다시 `CREATE`) 처음부터 해도 된다 |
| Flyway: `No database found to handle jdbc:mysql` | `flyway-mysql` 라이브러리가 빠졌다 (2.1절) |
| 시각이 9시간 어긋난다 | URL에 `connectionTimeZone=Asia/Seoul`이 있는지, 값을 `setObject`/`getObject(..., LocalDateTime.class)`로 넣고 읽는지 확인 |
| 한글이 `???`로 저장된다 | DB를 `utf8mb4`로 만들었는지 확인 (1.2절) |
| 얼마 뒤 서버가 멈추고 `Connection is not available` | 연결을 닫지 않았다. `Connection`, `PreparedStatement`, `ResultSet`을 모두 `try (...)` 안에서 연다 |
| `Check constraint 'ck_cohort_reserved_count' is violated` | 자리를 두 번 반환했다. 자리 반환은 결제 상태 UPDATE가 1행을 바꿨을 때만 한다 (`db-design.md` 8.2) |
| `Duplicate entry` 오류가 서버 시작 때 난다 | 시작 데이터를 또 넣었다 (6장) |
| 숫자 컬럼이 NULL인데 0으로 읽힌다 | `rs.getLong` 대신 `rs.getObject("컬럼", Long.class)` |
| 저장소 테스트가 계속 "skipped" | `.env`에 `TEST_DB_URL`이 없거나 2.2절(테스트가 `.env` 읽기)을 안 했다 |
| SQL 문법 오류가 어디서 났는지 모르겠다 | 같은 SQL을 MySQL Workbench에서 `?` 대신 값을 넣어 직접 실행해 본다 |

**절대 하지 않기:** SQL을 문자열 이어 붙이기로 만들기 (`"... WHERE login_id = '" + loginId + "'"`). SQL 인젝션이 된다. 값은 항상 `?`로 넣는다.

---

## 10. 기존 문서와 달라진 점

이 안내서를 따르면서 기존 문서와 다르게 정한 것들이다. 작업을 마치면 해당 문서도 이렇게 고친다.

| 항목 | 기존 문서 | 이 안내서 | 이유 |
| --- | --- | --- | --- |
| 마이그레이션 위치 | 루트 `db/migration/` (`db-design.md` 3장) | `backend/src/main/resources/db/migration/` | Render의 Docker 빌드가 `backend/`만 봐서 루트 `db/`가 이미지에 안 들어간다 |
| 로컬 DB | Docker (`docker compose`) | 설치된 MySQL 8.4 | 이 컴퓨터에 Docker가 없다 |
| DB 테스트 | Testcontainers (`conventions.md` 5장) | 로컬 `bootcamp_test` DB, `TEST_DB_URL`이 있을 때만 | Docker 없이 할 수 있고, CI는 DB 테스트를 건너뛴다. Docker를 설치하면 Testcontainers로 바꿔도 된다 |
| 저장소와 트랜잭션 | 메서드가 `Connection`을 인자로 받음 (`db-design.md` 5장) | 인터페이스 그대로, 트랜잭션은 `ThreadLocal` 방식 (8장) | 서비스·테스트를 고치지 않아도 된다 |
| 지원서 잠금 | `SELECT ... FOR UPDATE` (`db-design.md` 8.3) | 메모리 잠금(`KeyedLocks`) 유지 | 서버가 한 대라 충분하다 |

---

## 11. 다 끝났을 때

- [ ] 저장소 8개 모두 `Jdbc...`이고, 각각 저장소 테스트가 있다
- [ ] 정원 선점·쿠폰 사용 동시성 테스트가 MySQL에서 통과한다
- [ ] 서버를 재시작해도 데이터가 남는다 (로컬, 운영 모두)
- [ ] 문서 수정: `CLAUDE.md` (현재 진행 단계, DB 결정), `db-design.md` (10장의 달라진 점), `conventions.md` 5장, `deploy.md` (데이터가 사라진다는 설명), `README.md` ("DB 없이 마무리" 부분)
- [ ] 다음 후보: 실제 메일 발송 + 모집 오픈 사전 알림, Redis 정원 선점과 k6 부하 비교 (`REQUIREMENTS.md` FR-EXT-05)
