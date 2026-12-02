package com.careerfit.course.dto;

import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CurriculumItem;
import com.careerfit.course.domain.FaqItem;
import com.careerfit.course.domain.Highlight;
import java.util.List;

/** 관리자 과정 상세 (수정 폼을 채울 때). 사용자용 응답과 달리 공개 여부를 포함한다. */
public record AdminCourseResponse(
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
        boolean isPublic
) {

    public static AdminCourseResponse from(Course course) {
        return new AdminCourseResponse(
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
                course.isPublic()
        );
    }
}
