package com.careerfit.course.dto;

import com.careerfit.cohort.dto.CohortResponse;
import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CurriculumItem;
import com.careerfit.course.domain.FaqItem;
import com.careerfit.course.domain.Highlight;
import java.util.List;

/** 과정 상세(U-03) 응답: 소개, 커리큘럼, 지원 대상, FAQ, 기수 목록 */
public record CourseDetailResponse(
        long id,
        String title,
        String category,
        String summary,
        String lead,
        String description,
        List<Highlight> highlights,
        List<String> tools,
        List<CurriculumItem> curriculum,
        String targetAudience,
        List<FaqItem> faq,
        List<CohortResponse> cohorts
) {

    public static CourseDetailResponse of(Course course, List<CohortResponse> cohorts) {
        return new CourseDetailResponse(
                course.getId(),
                course.getTitle(),
                course.getCategory().name(),
                course.getSummary(),
                course.getLead(),
                course.getDescription(),
                course.getHighlights(),
                course.getTools(),
                course.getCurriculum(),
                course.getTargetAudience(),
                course.getFaq(),
                cohorts
        );
    }
}
