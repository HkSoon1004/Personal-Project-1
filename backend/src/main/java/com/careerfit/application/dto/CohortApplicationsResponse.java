package com.careerfit.application.dto;

import com.careerfit.cohort.dto.AdminCohortResponse;
import java.util.List;
import java.util.Map;

/**
 * 기수별 지원자 목록 (GET /api/admin/cohorts/{cohortId}/applications, A-04).
 *
 * @param cohort       기수 정보 (화면 위쪽 현황)
 * @param counts       상태별 지원서 수. 상태 필터와 상관없이 기수 전체를 센다 (모든 상태가 0 이상으로 들어 있다)
 * @param applications 상태 필터에 맞는 지원서. 최근에 지원한 순
 */
public record CohortApplicationsResponse(
        AdminCohortResponse cohort,
        Map<String, Long> counts,
        List<AdminApplicationResponse> applications
) {
}
