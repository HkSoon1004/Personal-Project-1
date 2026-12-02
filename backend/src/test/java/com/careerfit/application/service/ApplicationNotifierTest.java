package com.careerfit.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.careerfit.application.domain.ApplicationAnswers;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CourseCategory;
import com.careerfit.global.mail.Mailer;
import com.careerfit.member.domain.Member;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 안내 메일 내용과, 메일이 실패해도 예외가 밖으로 나가지 않는지 확인한다. 실제 메일 대신 가짜 Mailer를 쓴다. */
class ApplicationNotifierTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);

    /** 보낸 메일을 모아 두는 가짜 */
    private record SentMail(String to, String subject, String body) {
    }

    private final List<SentMail> sent = new ArrayList<>();
    private final ApplicationNotifier notifier =
            new ApplicationNotifier((to, subject, body) -> sent.add(new SentMail(to, subject, body)));

    private final Member member = Member.signUp("user01", "user01@example.com", "hash", "김서연",
            "01012345678", "06236", "서울시", null, NOW).withId(1L);
    private final Course course = Course.register("백엔드 자바 스프링 부트캠프", CourseCategory.BACKEND, "요약", "리드",
            "설명", List.of(), List.of(), List.of(), "대상", List.of(), true).withId(1L);
    private final Cohort cohort = Cohort.register(1L, 12, NOW.minusDays(10), NOW.plusDays(10),
            LocalDate.of(2027, 1, 4), LocalDate.of(2027, 6, 25), 30, 10, 4_200_000).withId(1L);

    @Test
    void 합격_메일에는_과정_기수와_결제_기한이_들어간다() {
        CohortApplication accepted = CohortApplication.submit(1L, 1L,
                new ApplicationAnswers("지원합니다.", null, null), NOW.minusDays(1)).withId(1L).accept(NOW);

        notifier.notifyAccepted(member, accepted, cohort, course);

        assertThat(sent).hasSize(1);
        SentMail mail = sent.get(0);
        assertThat(mail.to()).isEqualTo("user01@example.com");
        assertThat(mail.subject()).contains("백엔드 자바 스프링 부트캠프 12기", "합격");
        assertThat(mail.body()).contains("김서연님", "2026년 12월 6일 10:00");
    }

    @Test
    void 불합격_메일() {
        notifier.notifyRejected(member, cohort, course);

        assertThat(sent).hasSize(1);
        assertThat(sent.get(0).subject()).contains("12기", "심사 결과");
        assertThat(sent.get(0).body()).contains("김서연님");
    }

    @Test
    void 메일_발송이_실패해도_예외를_던지지_않는다() {
        Mailer failing = (to, subject, body) -> {
            throw new IllegalStateException("메일 서버 연결 실패");
        };

        assertThatCode(() -> new ApplicationNotifier(failing).notifyRejected(member, cohort, course))
                .doesNotThrowAnyException();
    }
}
