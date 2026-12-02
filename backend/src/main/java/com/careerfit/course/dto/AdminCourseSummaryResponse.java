package com.careerfit.course.dto;

import com.careerfit.course.domain.Course;

/** 관리자 과정 목록(A-02)의 한 줄 */
public record AdminCourseSummaryResponse(
        long id,
        String title,
        String category,
        boolean isPublic,
        int cohortCount
) {

    public static AdminCourseSummaryResponse of(Course course, int cohortCount) {
        return new AdminCourseSummaryResponse(
                course.getId(),
                course.getTitle(),
                course.getCategory().name(),
                course.isPublic(),
                cohortCount
        );
    }
}
