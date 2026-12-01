package com.careerfit.global.http;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * HTTP 메서드 + 경로로 처리할 핸들러를 찾는다.
 * 경로에 {courseId}처럼 중괄호로 쓴 부분은 경로 변수가 된다.
 */
public class Router {

    private final List<Route> routes = new ArrayList<>();

    public void get(String pattern, Access access, Handler handler) {
        add("GET", pattern, access, handler);
    }

    public void post(String pattern, Access access, Handler handler) {
        add("POST", pattern, access, handler);
    }

    public void put(String pattern, Access access, Handler handler) {
        add("PUT", pattern, access, handler);
    }

    public void patch(String pattern, Access access, Handler handler) {
        add("PATCH", pattern, access, handler);
    }

    public void delete(String pattern, Access access, Handler handler) {
        add("DELETE", pattern, access, handler);
    }

    private void add(String method, String pattern, Access access, Handler handler) {
        routes.add(new Route(method, split(pattern), access, handler));
    }

    public Optional<RouteMatch> match(String method, String path) {
        String[] pathSegments = split(path);
        for (Route route : routes) {
            if (!route.method().equals(method)) {
                continue;
            }
            Map<String, String> pathVariables = route.matchPath(pathSegments);
            if (pathVariables != null) {
                return Optional.of(new RouteMatch(route, pathVariables));
            }
        }
        return Optional.empty();
    }

    /** "/api/me/" → ["api", "me"] (빈 칸과 끝의 / 는 무시) */
    private static String[] split(String path) {
        return Arrays.stream(path.split("/")).filter(s -> !s.isEmpty()).toArray(String[]::new);
    }

    public record Route(String method, String[] segments, Access access, Handler handler) {

        /** 경로가 맞으면 경로 변수 맵을, 안 맞으면 null을 돌려준다. */
        private Map<String, String> matchPath(String[] pathSegments) {
            if (segments.length != pathSegments.length) {
                return null;
            }
            Map<String, String> variables = new HashMap<>();
            for (int i = 0; i < segments.length; i++) {
                String segment = segments[i];
                if (segment.startsWith("{") && segment.endsWith("}")) {
                    variables.put(segment.substring(1, segment.length() - 1), pathSegments[i]);
                } else if (!segment.equals(pathSegments[i])) {
                    return null;
                }
            }
            return variables;
        }
    }

    public record RouteMatch(Route route, Map<String, String> pathVariables) {
    }
}
