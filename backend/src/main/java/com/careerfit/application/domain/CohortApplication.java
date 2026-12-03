package com.careerfit.application.domain;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 지원서 (application 테이블). 회원이 기수 하나에 내는 지원서이고, 이 프로젝트에서는 주문 역할도 한다.
 * (클래스 이름을 Application으로 하면 시작 클래스 com.careerfit.Application과 헷갈려서 CohortApplication으로 지었다)
 *
 * 상태는 의도가 드러나는 메서드(cancel, accept, reject)로만 바뀐다. 각 메서드는 바뀐 새 지원서를 돌려주고,
 * 허용되지 않은 전이(ApplicationStatus 참고)면 INVALID_APPLICATION_STATUS를 던진다.
 * 결제(confirm)는 M4 2단계에서 추가했고, 만료(expire)·환불(refund)도 같은 방식으로 추가한다.
 */
public class CohortApplication {

    /** 합격 후 결제 기한 (FR-REV-03, 기본 72시간) */
    public static final Duration PAYMENT_PERIOD = Duration.ofHours(72);

    private final Long id;
    private final long memberId;
    private final long cohortId;
    private final ApplicationStatus status;
    private final ApplicationAnswers answers;
    /** 결제 기한. 합격할 때 정해진다 */
    private final LocalDateTime paymentDueAt;
    /** 합격·불합격 처리 시각 */
    private final LocalDateTime reviewedAt;
    /** 지원 시각 */
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    private CohortApplication(Long id, long memberId, long cohortId, ApplicationStatus status,
                              ApplicationAnswers answers, LocalDateTime paymentDueAt, LocalDateTime reviewedAt,
                              LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.memberId = memberId;
        this.cohortId = cohortId;
        this.status = status;
        this.answers = answers;
        this.paymentDueAt = paymentDueAt;
        this.reviewedAt = reviewedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /** 지원서 제출. 처음 상태는 항상 심사중(SUBMITTED)이다. */
    public static CohortApplication submit(long memberId, long cohortId, ApplicationAnswers answers,
                                           LocalDateTime now) {
        return new CohortApplication(null, memberId, cohortId, ApplicationStatus.SUBMITTED, answers,
                null, null, now, now);
    }

    /** 본인 취소 (FR-APP-03). 심사 전(SUBMITTED)에만 할 수 있다. */
    public CohortApplication cancel(LocalDateTime now) {
        checkCanChangeTo(ApplicationStatus.CANCELED);
        return new CohortApplication(id, memberId, cohortId, ApplicationStatus.CANCELED, answers,
                paymentDueAt, reviewedAt, createdAt, now);
    }

    /** 합격 (FR-REV-02, 03). 결제 기한을 지금부터 72시간 뒤로 정한다. */
    public CohortApplication accept(LocalDateTime now) {
        checkCanChangeTo(ApplicationStatus.ACCEPTED);
        return new CohortApplication(id, memberId, cohortId, ApplicationStatus.ACCEPTED, answers,
                now.plus(PAYMENT_PERIOD), now, createdAt, now);
    }

    /** 불합격 (FR-REV-02) */
    public CohortApplication reject(LocalDateTime now) {
        checkCanChangeTo(ApplicationStatus.REJECTED);
        return new CohortApplication(id, memberId, cohortId, ApplicationStatus.REJECTED, answers,
                paymentDueAt, now, createdAt, now);
    }

    /** 수강 확정 (FR-PAY-05). 결제 승인이 끝났을 때 부른다. */
    public CohortApplication confirm(LocalDateTime now) {
        checkCanChangeTo(ApplicationStatus.CONFIRMED);
        return new CohortApplication(id, memberId, cohortId, ApplicationStatus.CONFIRMED, answers,
                paymentDueAt, reviewedAt, createdAt, now);
    }

    /** 결제 기한이 지났는지. 기한 시각 정각부터 지난 것으로 본다. 합격 전(기한 없음)이면 false */
    public boolean isPaymentDeadlinePassed(LocalDateTime now) {
        return paymentDueAt != null && !now.isBefore(paymentDueAt);
    }

    private void checkCanChangeTo(ApplicationStatus target) {
        if (!status.canChangeTo(target)) {
            throw new BusinessException(ErrorCode.INVALID_APPLICATION_STATUS,
                    status + "에서 " + target + "(으)로 바꿀 수 없습니다.");
        }
    }

    /** 저장소가 id를 붙여 돌려줄 때 쓴다. */
    public CohortApplication withId(long id) {
        return new CohortApplication(id, memberId, cohortId, status, answers, paymentDueAt, reviewedAt,
                createdAt, updatedAt);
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
