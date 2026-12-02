package com.careerfit.member;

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
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 실제 서버를 임의 포트로 띄우고 HttpClient로 호출하는 API 테스트 */
class AuthApiTest {

    private static final ObjectMapper JSON = ObjectMappers.create();
    private static final Map<String, Object> SIGNUP = Map.of(
            "loginId", "user01",
            "password", "password1",
            "email", "user01@example.com",
            "name", "홍길동",
            "phone", "010-1234-5678",
            "zipCode", "06236",
            "address", "서울시 강남구 테헤란로 1",
            "addressDetail", "101호"
    );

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
    void 회원가입하면_201과_회원_정보를_돌려주고_비밀번호는_내보내지_않는다() throws Exception {
        HttpResponse<String> response = post("/api/auth/signup", SIGNUP, null);

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("loginId").asText()).isEqualTo("user01");
        assertThat(body.get("phone").asText()).isEqualTo("01012345678");
        assertThat(body.get("role").asText()).isEqualTo("USER");
        assertThat(response.body()).doesNotContain("password");
    }

    @Test
    void 같은_아이디로_가입하면_409_DUPLICATE_LOGIN_ID() throws Exception {
        post("/api/auth/signup", SIGNUP, null);

        HttpResponse<String> response = post("/api/auth/signup", with(SIGNUP, "email", "other@example.com"), null);

        assertError(response, 409, "DUPLICATE_LOGIN_ID");
    }

    @Test
    void 같은_이메일로_가입하면_409_DUPLICATE_EMAIL() throws Exception {
        post("/api/auth/signup", SIGNUP, null);

        HttpResponse<String> response = post("/api/auth/signup", with(SIGNUP, "loginId", "user02"), null);

        assertError(response, 409, "DUPLICATE_EMAIL");
    }

    @Test
    void 입력값이_규칙에_맞지_않으면_400_INVALID_INPUT() throws Exception {
        HttpResponse<String> response = post("/api/auth/signup", with(SIGNUP, "password", "short"), null);

        assertError(response, 400, "INVALID_INPUT");
    }

    @Test
    void JSON이_아닌_요청은_거부한다() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("loginId=user01&password=password1"))
                .build();

        assertError(client.send(request, HttpResponse.BodyHandlers.ofString()), 400, "INVALID_INPUT");
    }

    @Test
    void 아이디와_이메일_중복확인() throws Exception {
        assertThat(availability("/api/auth/check-login-id?loginId=user01")).isTrue();

        post("/api/auth/signup", SIGNUP, null);

        assertThat(availability("/api/auth/check-login-id?loginId=user01")).isFalse();
        assertThat(availability("/api/auth/check-login-id?loginId=user02")).isTrue();
        assertThat(availability("/api/auth/check-email?email=" + encode("USER01@example.com"))).isFalse();
    }

    @Test
    void 형식이_틀린_아이디로_중복확인하면_400() throws Exception {
        assertError(get("/api/auth/check-login-id?loginId=AB", null), 400, "INVALID_INPUT");
    }

    @Test
    void 로그인하면_HttpOnly_세션_쿠키를_받고_내_정보를_조회할_수_있다() throws Exception {
        post("/api/auth/signup", SIGNUP, null);

        HttpResponse<String> login = post("/api/auth/login", Map.of("loginId", "user01", "password", "password1"), null);

        assertThat(login.statusCode()).isEqualTo(200);
        String setCookie = login.headers().firstValue("Set-Cookie").orElseThrow();
        assertThat(setCookie).startsWith("SESSION=").contains("HttpOnly", "SameSite=Lax", "Max-Age=604800");
        assertThat(login.body()).doesNotContain(sessionToken(setCookie)); // 토큰은 쿠키로만

        HttpResponse<String> me = get("/api/me", cookieHeader(setCookie));
        assertThat(me.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(me.body()).get("loginId").asText()).isEqualTo("user01");
    }

    @Test
    void 비밀번호가_틀리면_401_LOGIN_FAILED() throws Exception {
        post("/api/auth/signup", SIGNUP, null);

        HttpResponse<String> response = post("/api/auth/login", Map.of("loginId", "user01", "password", "wrongpass1"), null);

        assertError(response, 401, "LOGIN_FAILED");
        assertThat(response.headers().firstValue("Set-Cookie")).isEmpty();
    }

    @Test
    void 로그인하지_않고_내_정보를_조회하면_401_UNAUTHORIZED() throws Exception {
        assertError(get("/api/me", null), 401, "UNAUTHORIZED");
        assertError(get("/api/me", "SESSION=made-up-token"), 401, "UNAUTHORIZED");
    }

    @Test
    void 로그아웃하면_쿠키를_지우고_같은_토큰으로_더_이상_접근할_수_없다() throws Exception {
        post("/api/auth/signup", SIGNUP, null);
        String cookie = cookieHeader(post("/api/auth/login", Map.of("loginId", "user01", "password", "password1"), null)
                .headers().firstValue("Set-Cookie").orElseThrow());

        HttpResponse<String> logout = post("/api/auth/logout", null, cookie);

        assertThat(logout.statusCode()).isEqualTo(204);
        assertThat(logout.headers().firstValue("Set-Cookie").orElseThrow()).contains("Max-Age=0");
        assertError(get("/api/me", cookie), 401, "UNAUTHORIZED");
    }

    @Test
    void 내_정보를_수정하면_이름_연락처_주소만_바뀐다() throws Exception {
        String cookie = signUpAndLogin();
        Map<String, Object> update = Map.of(
                "name", "김철수",
                "phone", "010-9876-5432",
                "zipCode", "04524",
                "address", "서울시 중구 세종대로 110",
                "addressDetail", " ",
                // 바꿀 수 없는 값은 보내도 무시된다
                "loginId", "hacker",
                "email", "hacker@example.com"
        );

        HttpResponse<String> response = patch("/api/me", update, cookie);

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("name").asText()).isEqualTo("김철수");
        assertThat(body.get("phone").asText()).isEqualTo("01098765432");
        assertThat(body.get("zipCode").asText()).isEqualTo("04524");
        assertThat(body.get("address").asText()).isEqualTo("서울시 중구 세종대로 110");
        assertThat(body.get("addressDetail").isNull()).isTrue();
        assertThat(body.get("loginId").asText()).isEqualTo("user01");
        assertThat(body.get("email").asText()).isEqualTo("user01@example.com");

        // 다시 조회해도 바뀐 값이 나오고, 같은 비밀번호로 계속 로그인할 수 있다
        assertThat(JSON.readTree(get("/api/me", cookie).body()).get("name").asText()).isEqualTo("김철수");
        assertThat(post("/api/auth/login", Map.of("loginId", "user01", "password", "password1"), null)
                .statusCode()).isEqualTo(200);
    }

    @Test
    void 내_정보_수정_값이_규칙에_맞지_않으면_400이고_아무것도_바뀌지_않는다() throws Exception {
        String cookie = signUpAndLogin();

        HttpResponse<String> response = patch("/api/me",
                Map.of("name", "김철수", "phone", "1234", "zipCode", "04524", "address", "서울시"), cookie);

        assertError(response, 400, "INVALID_INPUT");
        assertThat(JSON.readTree(get("/api/me", cookie).body()).get("name").asText()).isEqualTo("홍길동");
    }

    @Test
    void 로그인하지_않고_내_정보를_수정하면_401() throws Exception {
        HttpResponse<String> response = patch("/api/me",
                Map.of("name", "김철수", "phone", "01098765432", "zipCode", "04524", "address", "서울시"), null);

        assertError(response, 401, "UNAUTHORIZED");
    }

    @Test
    void 관리자_환경_변수가_있으면_서버_시작_시_관리자로_로그인할_수_있다() throws Exception {
        server.stop();
        server = Application.start(new AppConfig(0, false, new AdminAccount("admin", "admin1234")),
                Clocks.seoul(), new BcryptPasswordHasher(4));

        HttpResponse<String> login = post("/api/auth/login", Map.of("loginId", "admin", "password", "admin1234"), null);

        assertThat(login.statusCode()).isEqualTo(200);
        String cookie = cookieHeader(login.headers().firstValue("Set-Cookie").orElseThrow());
        assertThat(JSON.readTree(get("/api/me", cookie).body()).get("role").asText()).isEqualTo("ADMIN");
    }

    @Test
    void 헬스_체크는_로그인_없이_200() throws Exception {
        HttpResponse<String> response = get("/api/health", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(response.body()).get("status").asText()).isEqualTo("ok");
    }

    @Test
    void 없는_경로는_404_NOT_FOUND() throws Exception {
        assertError(get("/api/nothing", null), 404, "NOT_FOUND");
    }

    // ---- 도우미 ----

    /** SIGNUP으로 가입하고 로그인한 뒤, 다음 요청에 붙일 쿠키를 돌려준다. */
    private String signUpAndLogin() throws Exception {
        post("/api/auth/signup", SIGNUP, null);
        return cookieHeader(post("/api/auth/login", Map.of("loginId", "user01", "password", "password1"), null)
                .headers().firstValue("Set-Cookie").orElseThrow());
    }

    private HttpResponse<String> patch(String path, Object body, String cookie) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        if (cookie != null) {
            builder.header("Cookie", cookie);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, Object body, String cookie) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        if (cookie != null) {
            builder.header("Cookie", cookie);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String cookie) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path)).GET();
        if (cookie != null) {
            builder.header("Cookie", cookie);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private boolean availability(String path) throws Exception {
        HttpResponse<String> response = get(path, null);
        assertThat(response.statusCode()).isEqualTo(200);
        return JSON.readTree(response.body()).get("available").asBoolean();
    }

    private void assertError(HttpResponse<String> response, int status, String code) throws Exception {
        assertThat(response.statusCode()).isEqualTo(status);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("code").asText()).isEqualTo(code);
        assertThat(body.get("message").asText()).isNotBlank();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + server.port() + path);
    }

    /** "SESSION=abc; Path=/; ..." → "SESSION=abc" (브라우저가 다음 요청에 붙여 보내는 형태) */
    private static String cookieHeader(String setCookie) {
        return setCookie.substring(0, setCookie.indexOf(';'));
    }

    private static String sessionToken(String setCookie) {
        return cookieHeader(setCookie).substring("SESSION=".length());
    }

    private static Map<String, Object> with(Map<String, Object> base, String key, Object value) {
        Map<String, Object> copy = new java.util.HashMap<>(base);
        copy.put(key, value);
        return copy;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
