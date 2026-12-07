package com.careerfit.cohort.dto;

import static com.careerfit.global.validation.Inputs.required;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 관리자 기수 등록·수정 요청 (POST /api/admin/cohorts, PUT /api/admin/cohorts/{id}).
 * 여기서는 빠진 값만 검사한다. 기간 순서·정원·가격 규칙은 도메인(Cohort)이 검사한다.
 * 얼리버드 가격·마감 시각은 선택이다. 둘 다 비우면 얼리버드가 없는 기수다.
 * 숫자를 int가 아닌 Integer로 받는 이유: int는 값이 빠지면 0이 되어 "안 보냄"과 "0을 보냄"을 구분할 수 없다.
 */
public record CohortRequest(
        Long courseId,
        Integer generation,
        LocalDateTime recruitStartAt,
        LocalDateTime recruitEndAt,
        LocalDate startDate,
        LocalDate endDate,
        Integer capacity,
        Integer minCapacity,
        Long price,
        /** 얼리버드 가격 (원). 얼리버드가 없으면 비운다 (FR-EXT-02) */
        Long earlyBirdPrice,
        /** 얼리버드 마감 시각. 얼리버드 가격과 함께 넣는다 */
        LocalDateTime earlyBirdEndAt
) {

    public CohortRequest {
        required(courseId, "과정");
        required(generation, "기수 번호");
        required(recruitStartAt, "모집 시작");
        required(recruitEndAt, "모집 마감");
        required(startDate, "개강일");
        required(endDate, "종강일");
        required(capacity, "정원");
        required(minCapacity, "최소 개강 인원");
        required(price, "가격");
    }
}
