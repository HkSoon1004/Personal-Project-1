package com.careerfit.application.domain;

/**
 * 지원서 문항의 답변 (application.answers JSON 컬럼).
 * 모든 과정이 같은 문항을 쓴다 (ERD 1.4). 입력값 검사는 요청 DTO(ApplicationRequest)가 먼저 끝낸다.
 *
 * @param motivation 지원 동기 (필수)
 * @param experience 관련 경험 (선택, 없으면 null)
 * @param channel    유입 경로 (선택, 없으면 null)
 */
public record ApplicationAnswers(String motivation, String experience, ApplicationChannel channel) {
}
