package com.careerfit.application.dto;

import com.careerfit.application.domain.ApplicationAnswers;
import com.careerfit.application.domain.ApplicationChannel;
import com.careerfit.global.validation.Inputs;

/**
 * 지원서 제출 요청 (POST /api/cohorts/{cohortId}/applications).
 * 생성자에서 입력값을 검사하고 정리한다. 이 객체가 만들어졌다면 모든 값이 규칙에 맞는 상태다.
 *
 * @param motivation 지원 동기 (필수, 2000자 이하)
 * @param experience 관련 경험 (선택, 2000자 이하. 비어 있으면 null)
 * @param channel    유입 경로 (선택. SEARCH / SNS / REFERRAL)
 */
public record ApplicationRequest(String motivation, String experience, ApplicationChannel channel) {

    public static final int MAX_ANSWER_LENGTH = 2000;

    public ApplicationRequest {
        motivation = Inputs.text(motivation, "지원 동기", MAX_ANSWER_LENGTH);
        experience = optionalText(experience, "관련 경험");
    }

    public ApplicationAnswers toAnswers() {
        return new ApplicationAnswers(motivation, experience, channel);
    }

    private static String optionalText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Inputs.text(value, fieldName, MAX_ANSWER_LENGTH);
    }
}
