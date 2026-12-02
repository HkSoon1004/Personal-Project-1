package com.careerfit.course.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.domain.FundingType;
import com.careerfit.cohort.dto.CohortResponse;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.cohort.repository.InMemoryCohortRepository;
import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CourseCategory;
import com.careerfit.course.dto.CourseDetailResponse;
import com.careerfit.course.dto.CourseSummaryResponse;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.course.repository.InMemoryCourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CourseServiceTest {

    private CourseRepository courseRepository;
    private CohortRepository cohortRepository;
    private CourseService courseService;

    @BeforeEach
    void setUp() {
        courseRepository = new InMemoryCourseRepository();
        cohortRepository = new InMemoryCohortRepository();
        courseService = new CourseService(courseRepository, cohortRepository);
    }

    @Test
    void 목록에는_공개된_과정만_나온다() {
        long open = saveCourse("공개 과정", CourseCategory.BACKEND, true);
        saveCourse("비공개 과정", CourseCategory.BACKEND, false);

        List<CourseSummaryResponse> courses = courseService.getPublicCourses(null);

        assertThat(courses).extracting(CourseSummaryResponse::id).containsExactly(open);
    }

    @Test
    void 분야로_거를_수_있다() {
        saveCourse("백엔드", CourseCategory.BACKEND, true);
        long design = saveCourse("디자인", CourseCategory.DESIGN, true);

        List<CourseSummaryResponse> courses = courseService.getPublicCourses(CourseCategory.DESIGN);

        assertThat(courses).extracting(CourseSummaryResponse::id).containsExactly(design);
    }

    @Test
    void 목록의_각_과정에는_그_과정의_기수만_기수_번호_순으로_붙는다() {
        long backend = saveCourse("백엔드", CourseCategory.BACKEND, true);
        long design = saveCourse("디자인", CourseCategory.DESIGN, true);
        saveCohort(backend, 13);
        saveCohort(design, 7);
        saveCohort(backend, 12);

        List<CourseSummaryResponse> courses = courseService.getPublicCourses(null);

        assertThat(courses.get(0).cohorts()).extracting(CohortResponse::generation).containsExactly(12, 13);
        assertThat(courses.get(1).cohorts()).extracting(CohortResponse::generation).containsExactly(7);
    }

    @Test
    void 기수가_없는_과정은_빈_목록이다() {
        saveCourse("백엔드", CourseCategory.BACKEND, true);

        assertThat(courseService.getPublicCourses(null).get(0).cohorts()).isEmpty();
    }

    @Test
    void 상세에는_기수의_남은_자리가_계산되어_나온다() {
        long courseId = saveCourse("백엔드", CourseCategory.BACKEND, true);
        cohortRepository.save(cohort(courseId, 12).withSampleState(CohortStatus.RECRUITING, 22));

        CourseDetailResponse detail = courseService.getPublicCourse(courseId);

        assertThat(detail.title()).isEqualTo("백엔드");
        CohortResponse cohort = detail.cohorts().get(0);
        assertThat(cohort.status()).isEqualTo("RECRUITING");
        assertThat(cohort.capacity()).isEqualTo(30);
        assertThat(cohort.remainingSeats()).isEqualTo(8);
    }

    @Test
    void 없는_과정과_비공개_과정의_상세는_404() {
        long hidden = saveCourse("비공개 과정", CourseCategory.BACKEND, false);

        assertNotFound(hidden);
        assertNotFound(999L);
    }

    @Test
    void 같은_과정에_같은_기수_번호는_등록할_수_없다() {
        long courseId = saveCourse("백엔드", CourseCategory.BACKEND, true);
        saveCohort(courseId, 12);

        assertThatThrownBy(() -> saveCohort(courseId, 12))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.DUPLICATE_COHORT_GENERATION);
    }

    private void assertNotFound(long courseId) {
        assertThatThrownBy(() -> courseService.getPublicCourse(courseId))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    private long saveCourse(String title, CourseCategory category, boolean isPublic) {
        return courseRepository.save(Course.register(title, category, "요약", "리드", "소개",
                List.of(), List.of(), List.of(), "대상", List.of(), isPublic)).getId();
    }

    private void saveCohort(long courseId, int generation) {
        cohortRepository.save(cohort(courseId, generation));
    }

    private static Cohort cohort(long courseId, int generation) {
        return Cohort.register(courseId, generation,
                LocalDateTime.of(2026, 12, 1, 0, 0), LocalDateTime.of(2026, 12, 31, 23, 59, 59),
                LocalDate.of(2027, 1, 4), LocalDate.of(2027, 6, 25),
                30, 10, 4_200_000L, FundingType.SELF);
    }
}
