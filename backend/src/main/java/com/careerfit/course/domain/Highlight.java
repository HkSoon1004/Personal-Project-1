package com.careerfit.course.domain;

/**
 * 과정 상세 상단의 핵심 수치 한 칸 (예: "실습 중심 커리큘럼" / "640시간").
 * 동작이 없는 값 객체(record)라 응답에도 그대로 쓴다.
 */
public record Highlight(String label, String value) {
}
