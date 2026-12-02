package com.careerfit.cohort.domain;

/** 기수 상태 (REQUIREMENTS.md 5장 "기수 상태"). 상태 변경은 관리자 기능(3단계)에서 만든다. */
public enum CohortStatus {
    /** 등록됨, 모집 전 */
    SCHEDULED,
    /** 모집 중. 이 상태에서만 지원할 수 있다 */
    RECRUITING,
    /** 모집 마감 */
    CLOSED,
    /** 교육 진행 중 */
    IN_PROGRESS,
    /** 교육 종료 */
    FINISHED,
    /** 폐강 */
    CANCELED
}
