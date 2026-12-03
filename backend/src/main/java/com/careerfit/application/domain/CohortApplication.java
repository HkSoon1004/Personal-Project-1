package com.careerfit.application.domain;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 지원서 (application 테이블). 회원이 기수 하나에 내는 지원서이고, 이 프로젝트에서는 주문 역할도 한다.
 * (클래스 이름을 Application으로 하면 시작 클래스 com.careerfit.Application과 헷갈려서 CohortApplication으로 지었다)
 *
 * 상태는 의도가 드러나는 메서드(cancel, accept, reject, confirm, expire, refund)로만 바뀐다. 각 메서드는 바뀐 새 지원서를 돌려주고,
 * 허용되지 않은 전이(ApplicationStatus 참고)면 INVALID_APPLICATION_STATUS를 던진다.
 */
public class CohortApplication {

    /** 합격 후 결제 기한 (FR-REV-03, 기본 72시간) */
    public static final Duration PAYMENT_PERIOD = Duration.ofHours(72);

    /** 결제 기한 안내 메일을 보내는 시점: 기한 24시간 전 (FR-NTF-01) */
    public static final Duration PAYMENT_REMINDER_BEFORE = Duration.ofHours(24);

    private final Long id;
    private final long memberId;
    private final long cohortId;
    private final ApplicationStatus status;
    private final ApplicationAnswers answers;
    /** 결제 기한. 합격할 때 정해진다 */
    private final LocalDateTime paymentDueAt;
    /** "결제 기한 24시간 전" 안내 메일을 보낸 시각. 값이 있으면 다시 보내지 않는다 */
    private final LocalDateTime paymentReminderSentAt;
    /** 합격·불합격 처리 시각 */
    private final LocalDateTime reviewedAt;
    /** 지원 시각 */
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    private CohortApplication(Long id, long memberId, long cohortId, ApplicationStatus status,
                              ApplicationAnswers answers, LocalDateTime paymentDueAt,
                              LocalDateTime paymentReminderSentAt, LocalDateTime reviewedAt,
                              LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.memberId = memberId;
        this.cohortId = cohortId;
        this.status = status;
        this.answers = answers;
        this.paymentDueAt = paymentDueAt;
        this.paymentReminderSentAt = paymentReminderSentAt;
        this.reviewedAt = reviewedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /** 지원서 제출. 처음 상태는 항상 심사중(SUBMITTED)이다. */
    public static CohortApplication submit(long memberId, long cohortId, ApplicationAnswers answers,
                                           LocalDateTime now) {
        return new CohortApplication(null, memberId, cohortId, ApplicationStatus.SUBMITTED, answers,
                null, null, null, now, now);
    }

    /** 본인 취소 (FR-APP-03). 심사 전(SUBMITTED)에만 할 수 있다. */
    public CohortApplication cancel(LocalDateTime now) {
        return changeStatus(ApplicationStatus.CANCELED, now);
    }

    /** 합격 (FR-REV-02, 03). 결제 기한을 지금부터 72시간 뒤로 정한다. */
    public CohortApplication accept(LocalDateTime now) {
        checkCanChangeTo(ApplicationStatus.ACCEPTED);
        return new CohortApplication(id, memberId, cohortId, ApplicationStatus.ACCEPTED, answers,
                now.plus(PAYMENT_PERIOD), paymentReminderSentAt, now, createdAt, now);
    }

    /** 불합격 (FR-REV-02) */
    public CohortApplication reject(LocalDateTime now) {
        checkCanChangeTo(ApplicationStatus.REJECTED);
        return new CohortApplication(id, memberId, cohortId, ApplicationStatus.REJECTED, answers,
                paymentDueAt, paymentReminderSentAt, now, createdAt, now);
    }

    /** 수강 확정 (FR-PAY-05). 결제 승인이 끝났을 때 부른다. */
    public CohortApplication confirm(LocalDateTime now) {
        return changeStatus(ApplicationStatus.CONFIRMED, now);
    }

    /** 결제 기한 만료 (FR-PAY-09). 합격(ACCEPTED) 상태에서 기한까지 결제하지 않았을 때 */
    public CohortApplication expire(LocalDateTime now) {
        return changeStatus(ApplicationStatus.EXPIRED, now);
    }

    /** 환불 완료 (FR-RFD-04). 수강 확정(CONFIRMED)에서만 갈 수 있다. */
    public CohortApplication refund(LocalDateTime now) {
        return changeStatus(ApplicationStatus.REFUNDED, now);
    }

    /** "결제 기한 24시간 전" 안내 메일을 보냈다고 기록한다. 상태는 바뀌지 않는다. */
    public CohortApplication markPaymentReminderSent(LocalDateTime now) {
        return new CohortApplication(id, memberId, cohortId, status, answers, paymentDueAt, now, reviewedAt,
                createdAt, now);
    }

    /** 결제 기한이 지났는지. 기한 시각 정각부터 지난 것으로 본다. 합격 전(기한 없음)이면 false */
    public boolean isPaymentDeadlinePassed(LocalDateTime now) {
        return paymentDueAt != null && !now.isBefore(paymentDueAt);
    }

    /**
     * 지금 "결제 기한 24시간 전" 안내 메일을 보낼 차례인지.
     * 합격 상태이고, 기한 24시간 전부터 기한 전까지이며, 아직 보내지 않았을 때 true
     */
    public boolean needsPaymentReminder(LocalDateTime now) {
        return status == ApplicationStatus.ACCEPTED
                && paymentReminderSentAt == null
                && paymentDueAt != null
                && !now.isBefore(paymentDueAt.minus(PAYMENT_REMINDER_BEFORE))
                && !isPaymentDeadlinePassed(now);
    }

    private CohortApplication changeStatus(ApplicationStatus target, LocalDateTime now) {
        checkCanChangeTo(target);
        return new CohortApplication(id, memberId, cohortId, target, answers, paymentDueAt, paymentReminderSentAt,
                reviewedAt, createdAt, now);
    }

    private void checkCanChangeTo(ApplicationStatus target) {
        if (!status.canChangeTo(target)) {
            throw new BusinessException(ErrorCode.INVALID_APPLICATION_STATUS,
                    status + "에서 " + target + "(으)로 바꿀 수 없습니다.");
        }
    }

    /** 저장소가 id를 붙여 돌려줄 때 쓴다. */
    public CohortApplication withId(long id) {
        return new CohortApplication(id, memberId, cohortId, status, answers, paymentDueAt, paymentReminderSentAt,
                reviewedAt, createdAt, updatedAt);
    }

    public boolean isOwnedBy(long memberId) {
        return this.memberId == memberId;
    }

    public Long getId() {
        return id;
    }

    public long getMemberId() {
        return memberId;
    }

    public long getCohortId() {
        return cohortId;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public ApplicationAnswers getAnswers() {
        return answers;
    }

    public LocalDateTime getPaymentDueAt() {
        return paymentDueAt;
    }

    public LocalDateTime getPaymentReminderSentAt() {
        return paymentReminderSentAt;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
