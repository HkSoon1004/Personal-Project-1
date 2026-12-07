package com.careerfit.cohort.dto;

import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 관리자 기수 정보 (A-03). 사용자용과 달리 최소 개강 인원, 찬 자리 수, 다음에 바꿀 수 있는 상태까지 준다.
 *
 * @param reservedCount 선점 중 + 결제 완료된 자리 수
 * @param nextStatus    상태 변경 버튼에 쓸 다음 상태. 더 바꿀 수 없으면 null
 */
public record AdminCohortResponse(
        long id,
        long courseId,
        String courseTitle,
        int generation,
        String status,
        String nextStatus,
        LocalDateTime recruitStartAt,
        LocalDateTime recruitEndAt,
        LocalDate startDate,
        LocalDate endDate,
        int capacity,
        int minCapacity,
        int reservedCount,
        int remainingSeats,
        long price,
        Long earlyBirdPrice,
        LocalDateTime earlyBirdEndAt
) {

    public static AdminCohortResponse of(Cohort cohort, String courseTitle) {
        CohortStatus next = cohort.nextStatus();
        return new AdminCohortResponse(
                cohort.getId(),
                cohort.getCourseId(),
                courseTitle,
                cohort.getGeneration(),
                cohort.getStatus().name(),
                next == null ? null : next.name(),
                cohort.getRecruitStartAt(),
                cohort.getRecruitEndAt(),
                cohort.getStartDate(),
                cohort.getEndDate(),
                cohort.getCapacity(),
                cohort.getMinCapacity(),
                cohort.getReservedCount(),
                cohort.remainingSeats(),
                cohort.getPrice(),
                cohort.getEarlyBirdPrice(),
                cohort.getEarlyBirdEndAt()
        );
    }
}
