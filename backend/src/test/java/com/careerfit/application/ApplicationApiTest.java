package com.careerfit.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerfit.Application;
import com.careerfit.global.auth.BcryptPasswordHasher;
import com.careerfit.global.config.AppConfig;
import com.careerfit.global.http.ApiServer;
import com.careerfit.global.json.ObjectMappers;
import com.careerfit.global.time.Clocks;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 회원 지원서 API 테스트. 시작 데이터(SampleData)의 백엔드 과정(id 1)을 쓴다.
 * 12기는 모집 중(RECRUITING), 13기는 모집 전(SCHEDULED)이다.
 */
class ApplicationApiTest {

    private static final ObjectMapper JSON = ObjectMappers.create();
    private static final Map<String, Object> ANSWERS = Map.of(
            "motivation", "대용량 트래픽을 다루는 백엔드 개발자가 되고 싶습니다.",
            "experience", "Spring Boot로 동아리 출석 API를 만들었습니다.",
            "channel", "SEARCH"
    );

    private ApiServer server;
    private final HttpClient client = HttpClient.newHttpClient();
    private String userCookie;
    private long recruitingCohortId;
    private long scheduledCohortId;

    @BeforeEach
    void startServer() throws Exception {
        server = Application.start(new AppConfig(0, false), Clocks.seoul(), new BcryptPasswordHasher(4));
        userCookie = signUpAndLogin("user01");

        JsonNode cohorts = JSON.readTree(send("GET", "/api/courses/1", null, null).body()).get("cohorts");
        recruitingCohortId = cohortIdOfGeneration(cohorts, 12);
        scheduledCohortId = cohortIdOfGeneration(cohorts, 13);
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    // ---- 기수 조회 (U-05 위쪽 요약) ----

    @Test
    void 기수_하나와_과정_정보를_조회한다() throws Exception {
        HttpResponse<String> response = send("GET", "/api/cohorts/" + recruitingCohortId, null, null);

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.at("/course/id").asLong()).isEqualTo(1);
        assertThat(body.at("/course/title").asText()).isNotBlank();
        assertThat(body.at("/cohort/generation").asInt()).isEqualTo(12);
        assertThat(body.at("/cohort/status").asText()).isEqualTo("RECRUITING");
    }

    @Test
    void 없는_기수는_404() throws Exception {
        assertError(send("GET", "/api/cohorts/9999", null, null), 404, "NOT_FOUND");
    }

    // ---- 제출 ----

    @Test
    void 모집_중인_기수에_지원하면_201이고_심사중이다() throws Exception {
        HttpResponse<String> response = submit(recruitingCohortId, ANSWERS, userCookie);

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("id").asLong()).isPositive();
        assertThat(body.get("status").asText()).isEqualTo("SUBMITTED");
        // 초 단위까지만 (브라우저가 그대로 읽을 수 있는 형식)
        assertThat(body.get("appliedAt").asText()).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}");
        assertThat(body.get("paymentDueAt").isNull()).isTrue();
        assertThat(body.at("/answers/motivation").asText()).startsWith("대용량");
        assertThat(body.at("/answers/channel").asText()).isEqualTo("SEARCH");
        assertThat(body.at("/course/id").asLong()).isEqualTo(1);
        assertThat(body.at("/cohort/generation").asInt()).isEqualTo(12);
    }

    @Test
    void 선택_문항은_비워도_된다() throws Exception {
        HttpResponse<String> response = submit(recruitingCohortId,
                Map.of("motivation", "지원합니다.", "experience", "  "), userCookie);

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode answers = JSON.readTree(response.body()).get("answers");
        assertThat(answers.get("experience").isNull()).isTrue();
        assertThat(answers.get("channel").isNull()).isTrue();
    }

    @Test
    void 지원_동기가_없거나_유입_경로가_목록에_없으면_400() throws Exception {
        assertError(submit(recruitingCohortId, Map.of("motivation", " "), userCookie), 400, "INVALID_INPUT");
        assertError(submit(recruitingCohortId, Map.of("motivation", "지원합니다.", "channel", "TV"), userCookie),
                400, "INVALID_INPUT");
        assertError(submit(recruitingCohortId, Map.of("motivation", "가".repeat(2001)), userCookie),
                400, "INVALID_INPUT");
    }

    @Test
    void 모집_중이_아닌_기수에는_지원할_수_없다() throws Exception {
        assertError(submit(scheduledCohortId, ANSWERS, userCookie), 400, "COHORT_NOT_RECRUITING");
    }

    @Test
    void 없는_기수에_지원하면_404() throws Exception {
        assertError(submit(9999, ANSWERS, userCookie), 404, "NOT_FOUND");
    }

    @Test
    void 같은_기수에_두_번_지원하면_409() throws Exception {
        submit(recruitingCohortId, ANSWERS, userCookie);

        assertError(submit(recruitingCohortId, ANSWERS, userCookie), 409, "DUPLICATE_APPLICATION");
    }

    @Test
    void 로그인하지_않으면_지원할_수_없다() throws Exception {
        assertError(submit(recruitingCohortId, ANSWERS, null), 401, "UNAUTHORIZED");
    }

    // ---- 조회 ----

    @Test
    void 내_지원_현황에는_내_지원서만_나온다() throws Exception {
        submit(recruitingCohortId, ANSWERS, userCookie);
        String otherCookie = signUpAndLogin("user02");
        submit(recruitingCohortId, ANSWERS, otherCookie);

        JsonNode mine = JSON.readTree(send("GET", "/api/me/applications", null, userCookie).body());

        assertThat(mine).hasSize(1);
        assertThat(mine.get(0).get("status").asText()).isEqualTo("SUBMITTED");
        assertThat(mine.get(0).at("/cohort/id").asLong()).isEqualTo(recruitingCohortId);
    }

    @Test
    void 지원서_하나를_조회한다_다른_회원의_지원서는_403() throws Exception {
        long id = applicationId(submit(recruitingCohortId, ANSWERS, userCookie));

        HttpResponse<String> mine = send("GET", "/api/applications/" + id, null, userCookie);
        assertThat(mine.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(mine.body()).get("id").asLong()).isEqualTo(id);

        String otherCookie = signUpAndLogin("user02");
        assertError(send("GET", "/api/applications/" + id, null, otherCookie), 403, "FORBIDDEN");
        assertError(send("GET", "/api/applications/9999", null, userCookie), 404, "NOT_FOUND");
    }

    // ---- 취소 ----

    @Test
    void 심사중인_지원서를_취소하면_CANCELED가_되고_다시_취소하면_400() throws Exception {
        long id = applicationId(submit(recruitingCohortId, ANSWERS, userCookie));

        HttpResponse<String> canceled = send("DELETE", "/api/applications/" + id, null, userCookie);

        assertThat(canceled.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(canceled.body()).get("status").asText()).isEqualTo("CANCELED");
        assertError(send("DELETE", "/api/applications/" + id, null, userCookie), 400, "INVALID_APPLICATION_STATUS");
    }

    @Test
    void 취소한_기수에는_다시_지원할_수_없다() throws Exception {
        long id = applicationId(submit(recruitingCohortId, ANSWERS, userCookie));
        send("DELETE", "/api/applications/" + id, null, userCookie);

        assertError(submit(recruitingCohortId, ANSWERS, userCookie), 409, "DUPLICATE_APPLICATION");
    }

    @Test
    void 다른_회원의_지원서는_취소할_수_없다() throws Exception {
        long id = applicationId(submit(recruitingCohortId, ANSWERS, userCookie));
        String otherCookie = signUpAndLogin("user02");

        assertError(send("DELETE", "/api/applications/" + id, null, otherCookie), 403, "FORBIDDEN");
        assertThat(JSON.readTree(send("GET", "/api/applications/" + id, null, userCookie).body())
                .get("status").asText()).isEqualTo("SUBMITTED");
    }

    // ---- 도우미 ----

    private HttpResponse<String> submit(long cohortId, Object answers, String cookie) throws Exception {
        return send("POST", "/api/cohorts/" + cohortId + "/applications", answers, cookie);
    }

    private static long applicationId(HttpResponse<String> response) throws Exception {
        assertThat(response.statusCode()).isEqualTo(201);
        return JSON.readTree(response.body()).get("id").asLong();
    }

    private String signUpAndLogin(String loginId) throws Exception {
        send("POST", "/api/auth/signup", Map.of("loginId", loginId, "password", "password1",
                "email", loginId + "@example.com", "name", "홍길동", "phone", "010-1234-5678",
                "zipCode", "06236", "address", "서울시 강남구"), null);
        HttpResponse<String> login = send("POST", "/api/auth/login",
                Map.of("loginId", loginId, "password", "password1"), null);
        String setCookie = login.headers().firstValue("Set-Cookie").orElseThrow();
        return setCookie.substring(0, setCookie.indexOf(';'));
    }

    private static long cohortIdOfGeneration(JsonNode cohorts, int generation) {
        for (JsonNode cohort : cohorts) {
            if (cohort.get("generation").asInt() == generation) {
                return cohort.get("id").asLong();
            }
        }
        throw new IllegalStateException("시작 데이터에 " + generation + "기가 없습니다.");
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
