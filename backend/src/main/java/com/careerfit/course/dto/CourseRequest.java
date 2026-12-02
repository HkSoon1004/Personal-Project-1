package com.careerfit.course.dto;

import static com.careerfit.global.validation.Inputs.list;
import static com.careerfit.global.validation.Inputs.required;
import static com.careerfit.global.validation.Inputs.text;

import com.careerfit.course.domain.CourseCategory;
import com.careerfit.course.domain.CurriculumItem;
import com.careerfit.course.domain.FaqItem;
import com.careerfit.course.domain.Highlight;
import java.util.List;

/**
 * 관리자 과정 등록·수정 요청 (POST /api/admin/courses, PUT /api/admin/courses/{id}).
 * 생성자에서 입력값을 검사하고 앞뒤 공백을 지운다. 이 객체가 만들어졌다면 모든 값이 규칙에 맞는 상태다.
 * 글자 수 한도는 DB 컬럼 크기(docs/erd.md)와 화면에서 읽기 좋은 길이를 기준으로 정했다.
 */
public record CourseRequest(
        String title,
        CourseCategory category,
        String summary,
        String lead,
        String description,
        List<Highlight> highlights,
        List<String> tools,
        List<CurriculumItem> curriculum,
        String targetAudience,
        List<FaqItem> faq,
        Boolean isPublic
) {

    public CourseRequest {
        title = text(title, "과정명", 100);
        category = required(category, "분야");
        summary = text(summary, "한 줄 소개", 255);
        lead = text(lead, "상단 소개", 500);
        description = text(description, "과정 소개", 5000);
        highlights = list(highlights, "핵심 수치", 6,
                h -> new Highlight(text(h.label(), "핵심 수치 이름", 30), text(h.value(), "핵심 수치 값", 30)));
        tools = list(tools, "사용 도구", 20, tool -> text(tool, "사용 도구", 30));
        curriculum = list(curriculum, "커리큘럼", 12,
                c -> new CurriculumItem(text(c.period(), "커리큘럼 기간", 30), text(c.title(), "커리큘럼 제목", 100),
                        text(c.description(), "커리큘럼 설명", 1000)));
        targetAudience = text(targetAudience, "지원 대상", 2000);
        faq = list(faq, "FAQ", 20,
                f -> new FaqItem(text(f.question(), "FAQ 질문", 200), text(f.answer(), "FAQ 답변", 2000)));
        // 공개 여부를 빼고 보내면 비공개로 저장한다 (ERD 기본값 FALSE와 같게)
        isPublic = isPublic != null && isPublic;
    }
}
