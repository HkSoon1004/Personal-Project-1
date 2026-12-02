package com.careerfit.course.dto;

import com.careerfit.cohort.dto.CohortResponse;

/** 기수 하나와 그 기수의 과정 (GET /api/cohorts/{cohortId}). 지원서 작성 화면(U-05) 위쪽의 요약에 쓴다. */
public record CohortWithCourseResponse(CourseRef course, CohortResponse cohort) {
}
