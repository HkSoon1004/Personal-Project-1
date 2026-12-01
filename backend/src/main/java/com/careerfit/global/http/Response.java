package com.careerfit.global.http;

import java.util.ArrayList;
import java.util.List;

/**
 * 컨트롤러가 돌려주는 응답. body는 JSON으로 바뀌고, null이면 본문 없이 보낸다.
 *
 * @param setCookies Set-Cookie 헤더 값 목록
 */
public record Response(int status, Object body, List<String> setCookies) {

    public static Response ok(Object body) {
        return new Response(200, body, List.of());
    }

    public static Response created(Object body) {
        return new Response(201, body, List.of());
    }

    public static Response noContent() {
        return new Response(204, null, List.of());
    }

    public Response withCookie(String setCookie) {
        List<String> cookies = new ArrayList<>(setCookies);
        cookies.add(setCookie);
        return new Response(status, body, List.copyOf(cookies));
    }
}
