package com.careerfit.application.service;

import com.careerfit.application.domain.CohortApplication;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.course.domain.Course;
import com.careerfit.global.mail.Mailer;
import com.careerfit.member.domain.Member;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 심사 결과 안내 메일 (FR-REV-03, FR-NTF-01)의 내용을 만들어 보낸다.
 * 메일을 보내지 못해도 심사 결과는 이미 저장됐으므로, 예외를 밖으로 던지지 않고 로그만 남긴다.
 */
public class ApplicationNotifier {

    private static final Logger log = LoggerFactory.getLogger(ApplicationNotifier.class);
    private static final DateTimeFormatter DUE_FORMAT = DateTimeFormatter.ofPattern("yyyy년 M월 d일 HH:mm");

    private final Mailer mailer;

    public ApplicationNotifier(Mailer mailer) {
        this.mailer = mailer;
    }

    /** 합격 안내: 결제 기한까지 결제해야 수강이 확정된다. */
    public void notifyAccepted(Member member, CohortApplication application, Cohort cohort, Course course) {
        String subject = "[커리어핏] " + course.getTitle() + " " + cohort.getGeneration() + "기 합격 안내";
        String body = member.getName() + "님, " + course.getTitle() + " " + cohort.getGeneration() + "기에 합격하셨습니다.\n"
                + "결제 기한(" + application.getPaymentDueAt().format(DUE_FORMAT) + ")까지 마이페이지에서 결제하시면 수강이 확정됩니다.\n"
                + "기한이 지나면 합격이 취소됩니다.";
        send(member, subject, body);
    }

    /** 결제 기한 24시간 전 안내 (FR-NTF-01) */
    public void notifyPaymentReminder(Member member, CohortApplication application, Cohort cohort, Course course) {
        String subject = "[커리어핏] " + course.getTitle() + " " + cohort.getGeneration() + "기 결제 기한 안내";
        String body = member.getName() + "님, " + course.getTitle() + " " + cohort.getGeneration() + "기 결제 기한이 24시간 남았습니다.\n"
                + "결제 기한(" + application.getPaymentDueAt().format(DUE_FORMAT) + ")까지 마이페이지에서 결제하시면 수강이 확정됩니다.\n"
                + "기한이 지나면 합격이 취소됩니다.";
        send(member, subject, body);
    }

    /** 불합격 안내 */
    public void notifyRejected(Member member, Cohort cohort, Course course) {
        String subject = "[커리어핏] " + course.getTitle() + " " + cohort.getGeneration() + "기 심사 결과 안내";
        String body = member.getName() + "님, " + course.getTitle() + " " + cohort.getGeneration() + "기에 지원해 주셔서 감사합니다.\n"
                + "아쉽게도 이번 기수에는 함께하지 못하게 되었습니다. 다음 기수 모집 때 다시 만나기를 바랍니다.";
        send(member, subject, body);
    }

    /**
     * 폐강 안내 (FR-EXT-04). 수강 확정자에게는 전액 환불 안내를, 심사중·합격자에게는 지원이 진행되지 않는다는 안내를 보낸다.
     */
    public void notifyCohortCanceled(Member member, Cohort cohort, Course course, boolean paid) {
        String name = course.getTitle() + " " + cohort.getGeneration() + "기";
        String subject = "[커리어핏] " + name + " 폐강 안내";
        String body = member.getName() + "님, " + name + "가 최소 개강 인원에 미치지 못해 폐강되었습니다.\n"
                + (paid ? "결제하신 금액은 전액 환불됩니다. 환불이 완료되면 따로 안내해 드립니다."
                        : "지원하신 내용은 더 진행되지 않습니다.")
                + "\n다음 기수 모집 때 다시 만나기를 바랍니다.";
        send(member, subject, body);
    }

    private void send(Member member, String subject, String body) {
        try {
            mailer.send(member.getEmail(), subject, body);
        } catch (Exception e) {
            log.error("안내 메일 발송 실패 (회원 id {}): {}", member.getId(), subject, e);
        }
    }
}
