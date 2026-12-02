package com.careerfit.application.domain;

import java.util.Set;

/**
 * 지원서 상태 (REQUIREMENTS.md 5장 상태 머신).
 * 어떤 상태에서 어떤 상태로 갈 수 있는지를 이 enum 한 곳에 모아 두고, 지원서는 바꾸기 전에 항상 여기에 묻는다.
 *
 * <pre>
 * SUBMITTED → ACCEPTED | REJECTED | CANCELED
 * ACCEPTED  → CONFIRMED | EXPIRED
 * CONFIRMED → REFUNDED | COMPLETED
 * CANCELED, REJECTED, EXPIRED, REFUNDED, COMPLETED : 종료 상태 (더 바뀌지 않는다)
 * </pre>
 */
public enum ApplicationStatus {
    /** 심사중: 지원서 제출 직후 */
    SUBMITTED,
    /** 합격·결제대기: 결제 기한 안에 결제해야 한다 */
    ACCEPTED,
    /** 수강 확정: 결제 승인 완료 */
    CONFIRMED,
    /** 수료 (3차) */
    COMPLETED,
    /** 지원 취소 */
    CANCELED,
    /** 불합격 */
    REJECTED,
    /** 결제 기한 만료 */
    EXPIRED,
    /** 환불 완료 */
    REFUNDED;

    /** 이 상태에서 바로 갈 수 있는 다음 상태들 */
    public Set<ApplicationStatus> nextStatuses() {
        return switch (this) {
            case SUBMITTED -> Set.of(ACCEPTED, REJECTED, CANCELED);
            case ACCEPTED -> Set.of(CONFIRMED, EXPIRED);
            case CONFIRMED -> Set.of(REFUNDED, COMPLETED);
            case COMPLETED, CANCELED, REJECTED, EXPIRED, REFUNDED -> Set.of();
        };
    }

    public boolean canChangeTo(ApplicationStatus target) {
        return nextStatuses().contains(target);
    }

    /** 종료 상태: 더 이상 바뀌지 않는다 */
    public boolean isFinal() {
        return nextStatuses().isEmpty();
    }
}
