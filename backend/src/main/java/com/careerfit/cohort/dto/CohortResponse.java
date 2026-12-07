package com.careerfit.cohort.dto;

import com.careerfit.cohort.domain.Cohort;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 사용자 화면에 보여 줄 기수 정보.
 * 내부 값인 선점 수(reservedCount)와 최소 개강 인원은 내보내지 않고, 남은 자리만 계산해서 준다.
 */
public record CohortResponse(
        long id,
        int generation,
        String status,
        LocalDateTime recruitStartAt,
        LocalDateTime recruitEndAt,
        LocalDate startDate,
        LocalDate endDate,
        int capacity,
        int remainingSeats,
        long price,
        /** 얼리버드 가격. 없으면 null. 화면은 마감 시각이 지나지 않았을 때만 보여 준다 */
        Long earlyBirdPrice,
        LocalDateTime earlyBirdEndAt
) {

    public static CohortResponse from(Cohort cohort) {
        return new CohortResponse(
                cohort.getId(),
                cohort.getGeneration(),
                cohort.getStatus().name(),
                cohort.getRecruitStartAt(),
                cohort.getRecruitEndAt(),
                cohort.getStartDate(),
                cohort.getEndDate(),
                cohort.getCapacity(),
                cohort.remainingSeats(),
                cohort.getPrice(),
                cohort.getEarlyBirdPrice(),
                cohort.getEarlyBirdEndAt()
        );
    }
}
