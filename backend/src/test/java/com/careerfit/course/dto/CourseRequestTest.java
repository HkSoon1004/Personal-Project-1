package com.careerfit.course.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.course.domain.CourseCategory;
import com.careerfit.course.domain.CurriculumItem;
import com.careerfit.course.domain.FaqItem;
import com.careerfit.course.domain.Highlight;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class CourseRequestTest {

    @Test
    void 앞뒤_공백을_지우고_목록_항목도_정리한다() {
        CourseRequest request = new CourseRequest("  백엔드 과정  ", CourseCategory.BACKEND, " 요약 ", "리드", "소개",
                List.of(new Highlight(" 실습 ", " 640시간 ")), List.of(" Java "),
                List.of(new CurriculumItem("1~2개월차", " 제목 ", "설명")), "대상",
                List.of(new FaqItem(" 질문 ", " 답변 ")), true);

        assertThat(request.title()).isEqualTo("백엔드 과정");
        assertThat(request.summary()).isEqualTo("요약");
        assertThat(request.highlights()).containsExactly(new Highlight("실습", "640시간"));
        assertThat(request.tools()).containsExactly("Java");
        assertThat(request.curriculum().get(0).title()).isEqualTo("제목");
        assertThat(request.faq()).containsExactly(new FaqItem("질문", "답변"));
    }

    @Test
    void 목록을_빼고_보내면_빈_목록이고_공개_여부를_빼면_비공개다() {
        CourseRequest request = new CourseRequest("과정", CourseCategory.PM, "요약", "리드", "소개",
                null, null, null, "대상", null, null);

        assertThat(request.highlights()).isEmpty();
        assertThat(request.tools()).isEmpty();
        assertThat(request.curriculum()).isEmpty();
        assertThat(request.faq()).isEmpty();
        assertThat(request.isPublic()).isFalse();
    }

    @Test
    void 과정명과_분야는_필수() {
        assertInvalid(() -> new CourseRequest(" ", CourseCategory.PM, "요약", "리드", "소개",
                null, null, null, "대상", null, true));
        assertInvalid(() -> new CourseRequest("과정", null, "요약", "리드", "소개",
                null, null, null, "대상", null, true));
    }

    @Test
    void 과정명은_100자까지() {
        new CourseRequest("가".repeat(100), CourseCategory.PM, "요약", "리드", "소개", null, null, null, "대상", null, true);

        assertInvalid(() -> new CourseRequest("가".repeat(101), CourseCategory.PM, "요약", "리드", "소개",
                null, null, null, "대상", null, true));
    }

    @Test
    void 사용_도구는_20개까지이고_빈_항목은_안_된다() {
        new CourseRequest("과정", CourseCategory.PM, "요약", "리드", "소개",
                null, Collections.nCopies(20, "Java"), null, "대상", null, true);

        assertInvalid(() -> new CourseRequest("과정", CourseCategory.PM, "요약", "리드", "소개",
                null, Collections.nCopies(21, "Java"), null, "대상", null, true));
        assertInvalid(() -> new CourseRequest("과정", CourseCategory.PM, "요약", "리드", "소개",
                null, List.of(" "), null, "대상", null, true));
    }

    @Test
    void 커리큘럼_항목의_빈_칸도_검사한다() {
        assertInvalid(() -> new CourseRequest("과정", CourseCategory.PM, "요약", "리드", "소개",
                null, null, List.of(new CurriculumItem("1개월차", "", "설명")), "대상", null, true));
    }

    private static void assertInvalid(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }
}
