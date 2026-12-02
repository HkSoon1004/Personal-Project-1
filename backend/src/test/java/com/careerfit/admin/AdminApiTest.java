package com.careerfit.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerfit.Application;
import com.careerfit.global.auth.BcryptPasswordHasher;
import com.careerfit.global.config.AdminAccount;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 관리자 과정·기수 API 테스트. 서버를 관리자 계정과 함께 띄우고, 시작 데이터(과정 6개, 기수 7개) 위에서 확인한다.
 */
class AdminApiTest {

    private static final ObjectMapper JSON = ObjectMappers.create();

    private ApiServer server;
    private final HttpClient client = HttpClient.newHttpClient();
    private String adminCookie;

    @BeforeEach
    void startServer() throws Exception {
        server = Application.start(new AppConfig(0, false, new AdminAccount("admin", "admin1234")),
                Clocks.seoul(), new BcryptPasswordHasher(4));
        adminCookie = login("admin", "admin1234");
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    // ---- 권한 ----

    @Test
    void 로그인하지_않으면_401_일반_회원은_403() throws Exception {
        assertError(send("GET", "/api/admin/courses", null, null), 401, "UNAUTHORIZED");

        send("POST", "/api/auth/signup", Map.of("loginId", "user01", "password", "password1",
                "email", "user01@example.com", "name", "홍길동", "phone", "010-1234-5678",
                "zipCode", "06236", "address", "서울시 강남구"), null);
        String userCookie = login("user01", "password1");

        assertError(send("GET", "/api/admin/courses", null, userCookie), 403, "FORBIDDEN");
        assertError(send("POST", "/api/admin/courses", courseBody(true), userCookie), 403, "FORBIDDEN");
    }

    // ---- 과정 ----

    @Test
    void 과정_목록은_기수_수와_공개_여부를_보여_준다() throws Exception {
        JsonNode courses = JSON.readTree(send("GET", "/api/admin/courses", null, adminCookie).body());

        assertThat(courses).hasSize(6);
        assertThat(courses.get(0).get("isPublic").asBoolean()).isTrue();
        assertThat(courses.get(0).get("cohortCount").asInt()).isEqualTo(2);
    }

    @Test
    void 공개로_등록한_과정은_사용자_목록에_보인다() throws Exception {
        HttpResponse<String> created = send("POST", "/api/admin/courses", courseBody(true), adminCookie);

        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode course = JSON.readTree(created.body());
        assertThat(course.get("id").asLong()).isEqualTo(7);
        assertThat(course.get("title").asText()).isEqualTo("데이터 엔지니어링 부트캠프");
        assertThat(course.get("isPublic").asBoolean()).isTrue();
        assertThat(course.get("curriculum").get(0).get("title").asText()).isEqualTo("파이프라인 기초");

        assertThat(send("GET", "/api/courses/7", null, null).statusCode()).isEqualTo(200);
    }

    @Test
    void 비공개로_등록한_과정은_관리자에게만_보인다() throws Exception {
        send("POST", "/api/admin/courses", courseBody(false), adminCookie);

        assertError(send("GET", "/api/courses/7", null, null), 404, "NOT_FOUND");
        assertThat(JSON.readTree(send("GET", "/api/courses", null, null).body())).hasSize(6);
        assertThat(send("GET", "/api/admin/courses/7", null, adminCookie).statusCode()).isEqualTo(200);
    }

    @Test
    void 과정을_비공개로_수정하면_사용자_화면에서_사라진다() throws Exception {
        Map<String, Object> body = courseBody(false);
        body.put("title", "고친 제목");

        HttpResponse<String> updated = send("PUT", "/api/admin/courses/1", body, adminCookie);

        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(updated.body()).get("title").asText()).isEqualTo("고친 제목");
        assertError(send("GET", "/api/courses/1", null, null), 404, "NOT_FOUND");
    }

    @Test
    void 과정_입력값이_틀리면_400_없는_과정은_404() throws Exception {
        Map<String, Object> body = courseBody(true);
        body.put("title", "");
        assertError(send("POST", "/api/admin/courses", body, adminCookie), 400, "INVALID_INPUT");

        Map<String, Object> wrongCategory = courseBody(true);
        wrongCategory.put("category", "GAME");
        assertError(send("POST", "/api/admin/courses", wrongCategory, adminCookie), 400, "INVALID_INPUT");

        assertError(send("PUT", "/api/admin/courses/999", courseBody(true), adminCookie), 404, "NOT_FOUND");
    }

    // ---- 기수 ----

    @Test
    void 기수를_등록하면_모집_전_상태로_과정_상세에_보인다() throws Exception {
        HttpResponse<String> created = send("POST", "/api/admin/cohorts", cohortBody(1, 14), adminCookie);

        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode cohort = JSON.readTree(created.body());
        assertThat(cohort.get("status").asText()).isEqualTo("SCHEDULED");
        assertThat(cohort.get("nextStatus").asText()).isEqualTo("RECRUITING");
        assertThat(cohort.get("courseTitle").asText()).isEqualTo("백엔드 자바 스프링 부트캠프");
        assertThat(cohort.get("reservedCount").asInt()).isZero();

        JsonNode detail = JSON.readTree(send("GET", "/api/courses/1", null, null).body());
        assertThat(detail.get("cohorts")).extracting(c -> c.get("generation").asInt()).containsExactly(12, 13, 14);
    }

    @Test
    void 같은_과정에_같은_기수_번호는_409() throws Exception {
        assertError(send("POST", "/api/admin/cohorts", cohortBody(1, 12), adminCookie),
                409, "DUPLICATE_COHORT_GENERATION");
    }

    @Test
    void 기수_입력값이_틀리면_400_없는_과정이면_404() throws Exception {
        Map<String, Object> reversed = cohortBody(1, 14);
        reversed.put("recruitEndAt", "2027-01-01T00:00:00");
        assertError(send("POST", "/api/admin/cohorts", reversed, adminCookie), 400, "INVALID_INPUT");

        Map<String, Object> missing = cohortBody(1, 14);
        missing.remove("price");
        assertError(send("POST", "/api/admin/cohorts", missing, adminCookie), 400, "INVALID_INPUT");

        assertError(send("POST", "/api/admin/cohorts", cohortBody(999, 1), adminCookie), 404, "NOT_FOUND");
    }

    @Test
    void 기수를_수정할_때_과정은_바꿀_수_없고_정원은_찬_자리보다_줄일_수_없다() throws Exception {
        // 1번 기수 = 백엔드 12기 (정원 30, 찬 자리 22)
        Map<String, Object> body = cohortBody(1, 12);
        body.put("capacity", 25);
        HttpResponse<String> updated = send("PUT", "/api/admin/cohorts/1", body, adminCookie);
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(updated.body()).get("remainingSeats").asInt()).isEqualTo(3);
        assertThat(JSON.readTree(updated.body()).get("status").asText()).isEqualTo("RECRUITING");

        body.put("capacity", 21);
        assertError(send("PUT", "/api/admin/cohorts/1", body, adminCookie), 400, "INVALID_INPUT");

        assertError(send("PUT", "/api/admin/cohorts/1", cohortBody(2, 12), adminCookie), 400, "INVALID_INPUT");
    }

    @Test
    void 기수_상태는_다음_단계로만_바꿀_수_있다() throws Exception {
        // 2번 기수 = 백엔드 13기 (SCHEDULED)
        HttpResponse<String> changed = send("PATCH", "/api/admin/cohorts/2/status",
                Map.of("status", "RECRUITING"), adminCookie);
        assertThat(changed.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(changed.body()).get("nextStatus").asText()).isEqualTo("CLOSED");

        assertError(send("PATCH", "/api/admin/cohorts/2/status", Map.of("status", "FINISHED"), adminCookie),
                400, "INVALID_COHORT_STATUS");
        assertError(send("PATCH", "/api/admin/cohorts/2/status", Map.of("status", "NOPE"), adminCookie),
                400, "INVALID_INPUT");
    }

    @Test
    void 기수_목록을_과정과_상태로_거를_수_있다() throws Exception {
        assertThat(JSON.readTree(send("GET", "/api/admin/cohorts", null, adminCookie).body())).hasSize(7);
        assertThat(JSON.readTree(send("GET", "/api/admin/cohorts?courseId=1", null, adminCookie).body())).hasSize(2);
        JsonNode recruiting = JSON.readTree(send("GET", "/api/admin/cohorts?status=RECRUITING", null, adminCookie).body());
        assertThat(recruiting).hasSize(4);
        recruiting.forEach(c -> assertThat(c.get("status").asText()).isEqualTo("RECRUITING"));

        assertError(send("GET", "/api/admin/cohorts?status=NOPE", null, adminCookie), 400, "INVALID_INPUT");
    }

    // ---- 도우미 ----

    private static Map<String, Object> courseBody(boolean isPublic) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", "데이터 엔지니어링 부트캠프");
        body.put("category", "BACKEND");
        body.put("summary", "배치와 스트리밍 파이프라인 설계");
        body.put("lead", "데이터 파이프라인을 직접 설계하는 6개월 과정입니다.");
        body.put("description", "수집부터 적재, 서빙까지 경험합니다.");
        body.put("highlights", List.of(Map.of("label", "실습 중심 커리큘럼", "value", "600시간")));
        body.put("tools", List.of("Python", "Kafka"));
        body.put("curriculum", List.of(Map.of("period", "1~2개월차", "title", "파이프라인 기초", "description", "배치 처리")));
        body.put("targetAudience", "SQL 기초를 아는 분");
        body.put("faq", List.of());
        body.put("isPublic", isPublic);
        return body;
    }

    private static Map<String, Object> cohortBody(long courseId, int generation) {
        Map<String, Object> body = new HashMap<>();
        body.put("courseId", courseId);
        body.put("generation", generation);
        body.put("recruitStartAt", "2027-03-01T00:00:00");
        body.put("recruitEndAt", "2027-03-31T23:59:59");
        body.put("startDate", "2027-04-12");
        body.put("endDate", "2027-10-01");
        body.put("capacity", 30);
        body.put("minCapacity", 10);
        body.put("price", 4_200_000);
        body.put("fundingType", "SELF");
        return body;
    }

    private String login(String loginId, String password) throws Exception {
        HttpResponse<String> response = send("POST", "/api/auth/login",
                Map.of("loginId", loginId, "password", password), null);
        assertThat(response.statusCode()).isEqualTo(200);
        return response.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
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
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(JSON.readTree(response.body()).get("code").asText()).isEqualTo(code);
    }
}
