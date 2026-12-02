package com.careerfit.cohort.dto;

import static com.careerfit.global.validation.Inputs.required;

import com.careerfit.cohort.domain.CohortStatus;

/** 기수 상태 변경 요청 (PATCH /api/admin/cohorts/{id}/status) */
public record CohortStatusRequest(CohortStatus status) {

    public CohortStatusRequest {
        required(status, "상태");
    }
}
