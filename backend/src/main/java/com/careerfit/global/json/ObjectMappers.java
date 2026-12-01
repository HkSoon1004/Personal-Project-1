package com.careerfit.global.json;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/** 서버 전체에서 같은 JSON 설정을 쓰도록 ObjectMapper를 한 곳에서 만든다. */
public final class ObjectMappers {

    private ObjectMappers() {
    }

    public static ObjectMapper create() {
        return new ObjectMapper()
                // LocalDateTime 지원. 날짜는 숫자 배열이 아니라 "2026-12-01T10:00:00" 문자열로 내보낸다.
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                // 프론트가 DTO에 없는 필드를 더 보내도 오류로 보지 않는다.
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }
}
