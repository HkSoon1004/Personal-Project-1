package com.careerfit.global.http;

import com.careerfit.global.auth.Authenticator;
import com.careerfit.global.auth.LoginMember;
import com.careerfit.global.auth.SessionCookies;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.global.error.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 모든 요청이 거치는 입구. 순서:
 * 1. 경로 찾기 (없으면 404)
 * 2. 상태를 바꾸는 요청은 Content-Type: application/json 인지 확인 (CSRF 방어)
 * 3. 세션 쿠키로 로그인 회원 찾기 → 경로 권한 검사 (401 / 403)
 * 4. 컨트롤러 실행
 * 5. 예외를 { "code", "message" } 응답으로 바꾸기
 */
public class ApiHttpHandler implements HttpHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiHttpHandler.class);
    private static final int MAX_BODY_BYTES = 1024 * 1024;
    private static final Set<String> STATE_CHANGING_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final Router router;
    private final Authenticator authenticator;
    private final ObjectMapper objectMapper;

    public ApiHttpHandler(Router router, Authenticator authenticator, ObjectMapper objectMapper) {
        this.router = router;
        this.authenticator = authenticator;
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        long startNanos = System.nanoTime();
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        Response response;
        try {
            response = process(exchange, method, path);
        } catch (BusinessException e) {
            response = errorResponse(e);
        } catch (Exception e) {
            // 예상하지 못한 오류: 상세 내용은 로그에만 남기고, 응답에는 일반 메시지만 보낸다.
            log.error("처리 중 예상하지 못한 오류: {} {}", method, path, e);
            response = errorResponse(new BusinessException(ErrorCode.INTERNAL_ERROR));
        }

        try {
            write(exchange, response);
        } finally {
            long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000;
            // 쿼리스트링에는 이메일 같은 개인정보가 들어갈 수 있어 경로만 남긴다.
            log.info("{} {} -> {} ({}ms)", method, path, response.status(), elapsedMillis);
        }
    }

    private Response process(HttpExchange exchange, String method, String path) throws IOException {
        Router.RouteMatch match = router.match(method, path)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));

        if (STATE_CHANGING_METHODS.contains(method) && !isJson(exchange.getRequestHeaders())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "Content-Type은 application/json이어야 합니다.");
        }

        Map<String, String> cookies = parseCookies(exchange.getRequestHeaders());
        LoginMember loginMember = findLoginMember(cookies);
        checkAccess(match.route().access(), loginMember);

        Request request = new Request(method, path, match.pathVariables(), parseQuery(exchange.getRequestURI().getRawQuery()),
                cookies, readBody(exchange), loginMember, objectMapper);
        return match.route().handler().handle(request);
    }

    private LoginMember findLoginMember(Map<String, String> cookies) {
        String token = cookies.get(SessionCookies.NAME);
        if (token == null || token.isEmpty()) {
            return null;
        }
        return authenticator.authenticate(token).orElse(null);
    }

    private static void checkAccess(Access access, LoginMember loginMember) {
        if (access == Access.PUBLIC) {
            return;
        }
        if (loginMember == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (access == Access.ADMIN && !loginMember.isAdmin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    private static boolean isJson(Headers headers) {
        String contentType = headers.getFirst("Content-Type");
        return contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("application/json");
    }

    private static byte[] readBody(HttpExchange exchange) throws IOException {
        try (InputStream in = exchange.getRequestBody()) {
            byte[] body = in.readNBytes(MAX_BODY_BYTES + 1);
            if (body.length > MAX_BODY_BYTES) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "요청 본문이 너무 큽니다.");
            }
            return body;
        }
    }

    /** Cookie: a=1; SESSION=abc → { a=1, SESSION=abc } */
    private static Map<String, String> parseCookies(Headers headers) {
        Map<String, String> cookies = new HashMap<>();
        List<String> cookieHeaders = headers.get("Cookie");
        if (cookieHeaders == null) {
            return cookies;
        }
        for (String header : cookieHeaders) {
            for (String pair : header.split(";")) {
                int eq = pair.indexOf('=');
                if (eq > 0) {
                    cookies.putIfAbsent(pair.substring(0, eq).trim(), pair.substring(eq + 1).trim());
                }
            }
        }
        return cookies;
    }

    /** loginId=abc&x=1 → { loginId=abc, x=1 } (URL 인코딩 해제) */
    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> params = new HashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return params;
        }
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            String key = eq >= 0 ? pair.substring(0, eq) : pair;
            String value = eq >= 0 ? pair.substring(eq + 1) : "";
            params.putIfAbsent(decode(key), decode(value));
        }
        return params;
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "쿼리 파라미터 형식이 올바르지 않습니다.");
        }
    }

    private static Response errorResponse(BusinessException e) {
        return new Response(e.errorCode().status(), ErrorResponse.from(e), List.of());
    }

    private void write(HttpExchange exchange, Response response) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Cache-Control", "no-store");
        for (String setCookie : response.setCookies()) {
            headers.add("Set-Cookie", setCookie);
        }

        if (response.body() == null) {
            exchange.sendResponseHeaders(response.status(), -1);
            exchange.close();
            return;
        }

        byte[] bytes = objectMapper.writeValueAsBytes(response.body());
        headers.set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(response.status(), bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
