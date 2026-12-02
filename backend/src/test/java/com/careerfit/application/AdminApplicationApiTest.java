package com.careerfit.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerfit.Application;
import com.careerfit.global.auth.BcryptPasswordHasher;
import com.careerfit.global.config.AdminAccount;
import com.careerfit.global.config.AppConfig;
import com.careerfit.global.http.ApiServer;
import com.careerfit.global.json.ObjectMappers;
import com.careerfit.support.MutableClock;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 관리자 심사 API 테스트. 시각을 고정한 시계로 서버를 띄워 결제 기한(합격 + 72시간)을 정확히 확인한다.
 * 시작 데이터의 백엔드 12기(모집 중)에 두 회원이 지원한 상태에서 시작한다.
 */
class AdminApplicationApiTest {

    private static final ObjectMapper JSON = ObjectMappers.create();
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);

    private ApiServer server;
    private final HttpClient client = HttpClient.newHttpClient();
    private String adminCookie;
    private String user1Cookie;
    private long cohortId;
    private long application1;
    private long application2;

    @BeforeEach
    void startServer() throws Exception {
        server = Application.start(new AppConfig(0, false, new AdminAccount("admin", "admin1234")),
                new MutableClock(NOW, ZoneId.of("Asia/Seoul")), new BcryptPasswordHasher(4));
        adminCookie = login("admin", "admin1234");

        JsonNode cohorts = JSON.readTree(send("GET", "/api/courses/1", null, null).body()).get("cohorts");
        for (JsonNode cohort : cohorts) {
            if (cohort.get("generation").asInt() == 12) {
                cohortId = cohort.get("id").asLong();
            }
        }

        user1Cookie = signUpAndLogin("user01", "김서연");
        String user2Cookie = signUpAndLogin("user02", "이준호");
        application1 = apply(user1Cookie);
        application2 = apply(user2Cookie);
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    // ---- 목록 ----

    @Test
    void 기수별_지원자_목록과_상태별_개수를_조회한다() throws Exception {
        HttpResponse<String> response = send("GET", "/api/admin/cohorts/" + cohortId + "/applications", null, adminCookie);

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.at("/cohort/id").asLong()).isEqualTo(cohortId);
        assertThat(body.at("/cohort/courseTitle").asText()).isNotBlank();
        assertThat(body.at("/counts/SUBMITTED").asLong()).isEqualTo(2);
        assertThat(body.at("/counts/ACCEPTED").asLong()).isZero();
        assertThat(body.get("counts")).hasSize(8); // 모든 상태가 들어 있다

        JsonNode applications = body.get("applications");
        assertThat(applications).hasSize(2);
        JsonNode first = applications.get(0);
        assertThat(first.at("/applicant/name").asText()).isIn("김서연", "이준호");
        assertThat(first.at("/applicant/email").asText()).endsWith("@example.com");
        assertThat(first.at("/applicant/phone").asText()).isEqualTo("01012345678");
        assertThat(first.at("/answers/motivation").asText()).isNotBlank();
        assertThat(first.toString()).doesNotContain("address", "password");
    }

    @Test
    void 상태로_거르면_목록만_줄고_개수는_전체_기준이다() throws Exception {
        review(application1, "ACCEPTED");

        JsonNode body = JSON.readTree(send("GET",
                "/api/admin/cohorts/" + cohortId + "/applications?status=ACCEPTED", null, adminCookie).body());

        assertThat(body.get("applications")).hasSize(1);
        assertThat(body.at("/applications/0/id").asLong()).isEqualTo(application1);
        assertThat(body.at("/counts/SUBMITTED").asLong()).isEqualTo(1);
        assertThat(body.at("/counts/ACCEPTED").asLong()).isEqualTo(1);
    }

    @Test
    void 없는_상태로_거르면_400_없는_기수는_404() throws Exception {
        assertError(send("GET", "/api/admin/cohorts/" + cohortId + "/applications?status=WAITING", null, adminCookie),
                400, "INVALID_INPUT");
        assertError(send("GET", "/api/admin/cohorts/9999/applications", null, adminCookie), 404, "NOT_FOUND");
    }

    // ---- 심사 ----

    @Test
    void 합격하면_결제_기한이_72시간_뒤로_정해지고_회원_화면에도_보인다() throws Exception {
        HttpResponse<String> response = review(application1, "ACCEPTED");

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("status").asText()).isEqualTo("ACCEPTED");
        assertThat(body.get("reviewedAt").asText()).isEqualTo("2026-12-03T10:00:00");
        assertThat(body.get("paymentDueAt").asText()).isEqualTo("2026-12-06T10:00:00");

        JsonNode mine = JSON.readTree(send("GET", "/api/me/applications", null, user1Cookie).body()).get(0);
        assertThat(mine.get("status").asText()).isEqualTo("ACCEPTED");
        assertThat(mine.get("paymentDueAt").asText()).isEqualTo("2026-12-06T10:00:00");
    }

    @Test
    void 불합격하면_결제_기한은_없다() throws Exception {
        JsonNode body = JSON.readTree(review(application2, "REJECTED").body());

        assertThat(body.get("status").asText()).isEqualTo("REJECTED");
        assertThat(body.get("paymentDueAt").isNull()).isTrue();
    }

    @Test
    void 이미_심사한_지원서는_다시_심사할_수_없다() throws Exception {
        review(application1, "ACCEPTED");

        assertError(review(application1, "REJECTED"), 400, "INVALID_APPLICATION_STATUS");
    }

    @Test
    void 회원이_취소한_지원서는_심사할_수_없다() throws Exception {
        send("DELETE", "/api/applications/" + application1, null, user1Cookie);

        assertError(review(application1, "ACCEPTED"), 400, "INVALID_APPLICATION_STATUS");
    }

    @Test
    void 합격한_뒤에는_회원이_취소할_수_없다() throws Exception {
        review(application1, "ACCEPTED");

        assertError(send("DELETE", "/api/applications/" + application1, null, user1Cookie),
                400, "INVALID_APPLICATION_STATUS");
    }

    @Test
    void 심사_결과는_합격_불합격만_받는다() throws Exception {
        assertError(review(application1, "CONFIRMED"), 400, "INVALID_INPUT");
        assertError(review(application1, "PASS"), 400, "INVALID_INPUT");
        assertError(send("PATCH", "/api/admin/applications/" + application1 + "/review", Map.of(), adminCookie),
                400, "INVALID_INPUT");
        assertError(review(9999, "ACCEPTED"), 404, "NOT_FOUND");
    }

    // ---- 권한 ----

    @Test
    void 관리자가_아니면_목록과_심사_모두_막힌다() throws Exception {
        String path = "/api/admin/cohorts/" + cohortId + "/applications";
        assertError(send("GET", path, null, null), 401, "UNAUTHORIZED");
        assertError(send("GET", path, null, user1Cookie), 403, "FORBIDDEN");
        assertError(send("PATCH", "/api/admin/applications/" + application1 + "/review",
                Map.of("result", "ACCEPTED"), user1Cookie), 403, "FORBIDDEN");
    }

    // ---- 도우미 ----

    private HttpResponse<String> review(long applicationId, String result) throws Exception {
        return send("PATCH", "/api/admin/applications/" + applicationId + "/review",
                Map.of("result", result), adminCookie);
    }

    private long apply(String cookie) throws Exception {
        HttpResponse<String> response = send("POST", "/api/cohorts/" + cohortId + "/applications",
                Map.of("motivation", "백엔드 개발자가 되고 싶습니다."), cookie);
        assertThat(response.statusCode()).isEqualTo(201);
        return JSON.readTree(response.body()).get("id").asLong();
    }

    private String signUpAndLogin(String loginId, String name) throws Exception {
        send("POST", "/api/auth/signup", Map.of("loginId", loginId, "password", "password1",
                "email", loginId + "@example.com", "name", name, "phone", "010-1234-5678",
                "zipCode", "06236", "address", "서울시 강남구"), null);
        return login(loginId, "password1");
    }

    private String login(String loginId, String password) throws Exception {
        HttpResponse<String> login = send("POST", "/api/auth/login",
                Map.of("loginId", loginId, "password", password), null);
        String setCookie = login.headers().firstValue("Set-Cookie").orElseThrow();
        return setCookie.substring(0, setCookie.indexOf(';'));
    }

    private HttpResponse<String> send(String method, String path, Object body, String cookie) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + path))
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        if (!method.equals("GET")) {
            builder.header("Content-Type", "application/json");
        }
        if (cookie != null) {
            builder.header("Cookie", cookie);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void assertError(HttpResponse<String> response, int status, String code) throws Exception {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("code").asText()).isEqualTo(code);
        assertThat(body.get("message").asText()).isNotBlank();
    }
}
