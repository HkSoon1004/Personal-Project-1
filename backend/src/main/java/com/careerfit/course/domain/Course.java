package com.careerfit.course.domain;

import java.util.List;

/**
 * 과정 (course 테이블). 상품의 정체성이고, 실제로 모집·결제되는 단위는 기수(Cohort)다.
 * 하이라이트·도구·커리큘럼·FAQ는 화면이 항목별로 그리므로 목록으로 가진다. (DB에서는 JSON 컬럼)
 */
public class Course {

    private final Long id;
    private final String title;
    private final CourseCategory category;
    /** 목록 카드의 한 줄 소개 */
    private final String summary;
    /** 상세 상단의 소개 문단 */
    private final String lead;
    /** 상세 "과정 소개" 본문 */
    private final String description;
    private final List<Highlight> highlights;
    private final List<String> tools;
    private final List<CurriculumItem> curriculum;
    private final String targetAudience;
    private final List<FaqItem> faq;
    /** 공개된 과정만 사용자 화면에 보인다 */
    private final boolean isPublic;

    private Course(Long id, String title, CourseCategory category, String summary, String lead, String description,
                   List<Highlight> highlights, List<String> tools, List<CurriculumItem> curriculum,
                   String targetAudience, List<FaqItem> faq, boolean isPublic) {
        this.id = id;
        this.title = title;
        this.category = category;
        this.summary = summary;
        this.lead = lead;
        this.description = description;
        // 바깥에서 목록을 바꿔도 영향받지 않도록 복사해 둔다.
        this.highlights = List.copyOf(highlights);
        this.tools = List.copyOf(tools);
        this.curriculum = List.copyOf(curriculum);
        this.targetAudience = targetAudience;
        this.faq = List.copyOf(faq);
        this.isPublic = isPublic;
    }

    /** 새 과정. 입력값 검증은 관리자 등록 요청 DTO가 맡는다. */
    public static Course register(String title, CourseCategory category, String summary, String lead,
                                  String description, List<Highlight> highlights, List<String> tools,
                                  List<CurriculumItem> curriculum, String targetAudience, List<FaqItem> faq,
                                  boolean isPublic) {
        return new Course(null, title, category, summary, lead, description, highlights, tools, curriculum,
                targetAudience, faq, isPublic);
    }

    /**
     * 관리자 수정: id는 그대로 두고 내용과 공개 여부를 바꾼 새 과정을 돌려준다.
     * 과정을 숨길 때(비공개)도 이 메서드로 isPublic만 false로 바꿔 저장한다.
     */
    public Course changeContent(String title, CourseCategory category, String summary, String lead,
                                String description, List<Highlight> highlights, List<String> tools,
                                List<CurriculumItem> curriculum, String targetAudience, List<FaqItem> faq,
                                boolean isPublic) {
        return new Course(id, title, category, summary, lead, description, highlights, tools, curriculum,
                targetAudience, faq, isPublic);
    }

    /** 저장소가 id를 붙여 돌려줄 때 쓴다. */
    public Course withId(long id) {
        return new Course(id, title, category, summary, lead, description, highlights, tools, curriculum,
                targetAudience, faq, isPublic);
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public CourseCategory getCategory() {
        return category;
    }

    public String getSummary() {
        return summary;
    }

    public String getLead() {
        return lead;
    }

    public String getDescription() {
        return description;
    }

    public List<Highlight> getHighlights() {
        return highlights;
    }

    public List<String> getTools() {
        return tools;
    }

    public List<CurriculumItem> getCurriculum() {
        return curriculum;
    }

    public String getTargetAudience() {
        return targetAudience;
    }

    public List<FaqItem> getFaq() {
        return faq;
    }

    public boolean isPublic() {
        return isPublic;
    }
}
