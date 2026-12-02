package com.careerfit.course.dto;

import com.careerfit.cohort.dto.CohortResponse;
import com.careerfit.course.domain.Course;
import java.util.List;

/**
 * 과정 목록(카드)용 응답. 카드에 어떤 기수를 보여 줄지(모집중 → 모집예정 순)는 화면이 고르도록 기수 목록을 함께 준다.
 */
public record CourseSummaryResponse(
        long id,
        String title,
        String category,
        String summary,
        List<CohortResponse> cohorts
) {

    public static CourseSummaryResponse of(Course course, List<CohortResponse> cohorts) {
        return new CourseSummaryResponse(
                course.getId(),
                course.getTitle(),
                course.getCategory().name(),
                course.getSummary(),
                cohorts
        );
    }
}
