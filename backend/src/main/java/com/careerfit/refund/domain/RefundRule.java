package com.careerfit.refund.domain;

/**
 * 환불 규정의 어느 칸에 해당하는지 (REQUIREMENTS.md 6장). label은 화면에 그대로 보여 준다.
 */
public enum RefundRule {
    COHORT_CANCELED("폐강 · 결제액 전액 환불"),
    BEFORE_START("개강 전 · 결제액 전액 환불"),
    BEFORE_ONE_THIRD("교육 기간 1/3 경과 전 · 결제액의 2/3 환불"),
    BEFORE_HALF("교육 기간 1/2 경과 전 · 결제액의 1/2 환불"),
    AFTER_HALF("교육 기간 1/2 경과 후 · 환불 불가");

    private final String label;

    RefundRule(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
