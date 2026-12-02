package com.careerfit.course.domain;

/**
 * 커리큘럼 카드 한 장 (예: "1~2개월차" / "Java 핵심과 객체지향 설계" / 설명).
 * 동작이 없는 값 객체(record)라 응답에도 그대로 쓴다.
 */
public record CurriculumItem(String period, String title, String description) {
}
