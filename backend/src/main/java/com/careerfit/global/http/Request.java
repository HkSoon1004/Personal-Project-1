package com.careerfit.global.http;

import com.careerfit.global.auth.LoginMember;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;

/** 컨트롤러가 받는 요청. HttpExchange에서 필요한 값만 꺼내 정리해 둔다. */
public class Request {

    private final String method;
    private final String path;
    private final Map<String, String> pathVariables;
    private final Map<String, String> queryParams;
    private final Map<String, String> cookies;
    private final byte[] body;
    private final LoginMember loginMember;
    private final ObjectMapper objectMapper;

    public Request(String method, String path, Map<String, String> pathVariables, Map<String, String> queryParams,
                   Map<String, String> cookies, byte[] body, LoginMember loginMember, ObjectMapper objectMapper) {
        this.method = method;
        this.path = path;
        this.pathVariables = pathVariables;
        this.queryParams = queryParams;
        this.cookies = cookies;
        this.body = body;
        this.loginMember = loginMember;
        this.objectMapper = objectMapper;
    }

    public String method() {
        return method;
    }

    public String path() {
        return path;
    }

    /** /api/courses/{courseId} 의 courseId 같은 경로 변수 */
    public String pathVariable(String name) {
        return pathVariables.get(name);
    }

    /**
     * /api/courses/{courseId} 같은 경로의 숫자 id.
     * /api/courses/abc 처럼 숫자가 아니면 그런 대상이 없는 것으로 보고 404 NOT_FOUND.
     */
    public long pathId(String name) {
        try {
            return Long.parseLong(pathVariables.get(name));
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
    }

    /** ?loginId=abc 의 값. 없으면 null */
    public String queryParam(String name) {
        return queryParams.get(name);
    }

    public Optional<String> cookie(String name) {
        return Optional.ofNullable(cookies.get(name));
    }

    /**
     * 로그인 회원. Access.USER / ADMIN 경로에서는 ApiHttpHandler가 미리 확인하므로 항상 있다.
     * PUBLIC 경로에서 부르면 비로그인일 때 401을 던진다.
     */
    public LoginMember loginMember() {
        if (loginMember == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return loginMember;
    }

    /** 본문이 있는지. 본문이 선택인 요청(결제 준비)에서 쓴다. */
    public boolean hasBody() {
        return body.length > 0;
    }

    /**
     * 요청 본문 JSON을 DTO(record)로 바꾼다.
     * DTO 생성자의 입력 검증에서 던진 BusinessException은 그대로 전달한다.
     */
    public <T> T bodyAs(Class<T> type) {
        if (body.length == 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "요청 본문이 비어 있습니다.");
        }
        try {
            return objectMapper.readValue(body, type);
        } catch (IOException e) {
            // Jackson은 생성자에서 던진 예외를 자기 예외로 감싸므로, 원인 중에 BusinessException이 있는지 찾는다.
            for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                if (cause instanceof BusinessException businessException) {
                    throw businessException;
                }
            }
            throw new BusinessException(ErrorCode.INVALID_INPUT, "요청 형식이 올바르지 않습니다.");
        }
    }
}
