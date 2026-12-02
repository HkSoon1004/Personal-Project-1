package com.careerfit.application.dto;

import com.careerfit.application.domain.ApplicationAnswers;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.dto.CohortResponse;
import com.careerfit.course.domain.Course;
import com.careerfit.course.dto.CourseRef;
import java.time.LocalDateTime;

/**
 * 회원에게 보여 줄 지원서 (내 지원 현황, 지원 완료 화면).
 * 어느 과정·기수에 낸 지원서인지 화면이 바로 그릴 수 있게 과정과 기수 정보를 함께 담는다.
 *
 * @param appliedAt    지원 시각
 * @param paymentDueAt 결제 기한. 합격(ACCEPTED) 전에는 null
 */
public record ApplicationResponse(
        long id,
        String status,
        LocalDateTime appliedAt,
        LocalDateTime reviewedAt,
        LocalDateTime paymentDueAt,
        ApplicationAnswers answers,
        CourseRef course,
        CohortResponse cohort
) {

    public static ApplicationResponse of(CohortApplication application, Cohort cohort, Course course) {
        return new ApplicationResponse(
                application.getId(),
                application.getStatus().name(),
                application.getCreatedAt(),
                application.getReviewedAt(),
                application.getPaymentDueAt(),
                application.getAnswers(),
                CourseRef.from(course),
                CohortResponse.from(cohort)
        );
    }
}
