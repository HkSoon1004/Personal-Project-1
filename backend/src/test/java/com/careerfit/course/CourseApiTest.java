package com.careerfit.course;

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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 과정 조회 API 테스트. 서버가 뜰 때 넣는 시작 데이터(SampleData, 과정 6개)를 기준으로 확인한다.
 */
class CourseApiTest {

    private static final ObjectMapper JSON = ObjectMappers.create();

    private ApiServer server;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void startServer() throws Exception {
        server = Application.start(new AppConfig(0, false), Clocks.seoul(), new BcryptPasswordHasher(4));
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    @Test
    void 로그인하지_않아도_과정_목록을_볼_수_있다() throws Exception {
        HttpResponse<String> response = get("/api/courses");

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode courses = JSON.readTree(response.body());
        assertThat(courses).hasSize(6);
        JsonNode first = courses.get(0);
        assertThat(first.get("title").asText()).isEqualTo("백엔드 자바 스프링 부트캠프");
        assertThat(first.get("category").asText()).isEqualTo("BACKEND");
        assertThat(first.get("cohorts")).hasSize(2);
    }

    @Test
    void 분야로_거른_목록() throws Exception {
        JsonNode courses = JSON.readTree(get("/api/courses?category=BACKEND").body());

        assertThat(courses).hasSize(2);
        courses.forEach(course -> assertThat(course.get("category").asText()).isEqualTo("BACKEND"));
    }

    @Test
    void 없는_분야로_거르면_400_INVALID_INPUT() throws Exception {
        assertError(get("/api/courses?category=GAME"), 400, "INVALID_INPUT");
    }

    @Test
    void 과정_상세는_소개와_기수_목록을_함께_준다() throws Exception {
        HttpResponse<String> response = get("/api/courses/1");

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode course = JSON.readTree(response.body());
        assertThat(course.get("highlights")).hasSize(3);
        assertThat(course.get("curriculum").get(0).get("period").asText()).isEqualTo("1~2개월차");

        JsonNode cohort = course.get("cohorts").get(0);
        assertThat(cohort.get("generation").asInt()).isEqualTo(12);
        assertThat(cohort.get("status").asText()).isEqualTo("RECRUITING");
        assertThat(cohort.get("remainingSeats").asInt()).isEqualTo(8);
        assertThat(cohort.get("price").asLong()).isEqualTo(4_200_000L);
        assertThat(cohort.get("recruitEndAt").asText()).isEqualTo("2026-12-15T23:59:59");
        assertThat(cohort.get("startDate").asText()).isEqualTo("2027-01-04");
        // 내부 값은 내보내지 않는다
        assertThat(cohort.has("reservedCount")).isFalse();
        assertThat(cohort.has("minCapacity")).isFalse();
    }

    @Test
    void 없는_과정은_404_NOT_FOUND() throws Exception {
        assertError(get("/api/courses/999"), 404, "NOT_FOUND");
        assertError(get("/api/courses/abc"), 404, "NOT_FOUND");
    }

    // ---- 도우미 ----

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + path))
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static void assertError(HttpResponse<String> response, int status, String code) throws Exception {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(JSON.readTree(response.body()).get("code").asText()).isEqualTo(code);
    }
}
