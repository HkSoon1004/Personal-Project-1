package com.careerfit.application.dto;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.global.validation.Inputs;

/**
 * 심사 요청 (PATCH /api/admin/applications/{id}/review).
 *
 * @param result ACCEPTED(합격) 또는 REJECTED(불합격)
 */
public record ReviewRequest(ApplicationStatus result) {

    public ReviewRequest {
        Inputs.required(result, "심사 결과");
        if (result != ApplicationStatus.ACCEPTED && result != ApplicationStatus.REJECTED) {
            throw Inputs.invalid("심사 결과는 ACCEPTED(합격) 또는 REJECTED(불합격)여야 합니다.");
        }
    }
}
