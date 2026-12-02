package com.careerfit.cohort.domain;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 기수 (cohort 테이블). "백엔드 12기"처럼 실제로 모집·결제되는 단위다.
 * ERD의 CHECK 제약(정원·기간·가격)을 만들 때 먼저 검사해서, 잘못된 기수는 처음부터 만들어지지 않게 한다.
 */
public class Cohort {

    private final Long id;
    private final long courseId;
    /** 기수 번호 (12기 → 12) */
    private final int generation;
    private final LocalDateTime recruitStartAt;
    private final LocalDateTime recruitEndAt;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final int capacity;
    /** 최소 개강 인원 (2차 폐강 판단에 쓴다) */
    private final int minCapacity;
    /** 선점 중 + 결제 완료된 자리 수 (db-design.md 8장) */
    private final int reservedCount;
    /** 가격 (원) */
    private final long price;
    private final FundingType fundingType;
    private final CohortStatus status;

    private Cohort(Long id, long courseId, int generation, LocalDateTime recruitStartAt, LocalDateTime recruitEndAt,
                   LocalDate startDate, LocalDate endDate, int capacity, int minCapacity, int reservedCount,
                   long price, FundingType fundingType, CohortStatus status) {
        this.id = id;
        this.courseId = courseId;
        this.generation = generation;
        this.recruitStartAt = recruitStartAt;
        this.recruitEndAt = recruitEndAt;
        this.startDate = startDate;
        this.endDate = endDate;
        this.capacity = capacity;
        this.minCapacity = minCapacity;
        this.reservedCount = reservedCount;
        this.price = price;
        this.fundingType = fundingType;
        this.status = status;
    }

    /** 새 기수. 아직 아무도 자리를 잡지 않았고(reservedCount 0), 상태는 모집 전(SCHEDULED)이다. */
    public static Cohort register(long courseId, int generation, LocalDateTime recruitStartAt,
                                  LocalDateTime recruitEndAt, LocalDate startDate, LocalDate endDate,
                                  int capacity, int minCapacity, long price, FundingType fundingType) {
        validate(generation, recruitStartAt, recruitEndAt, startDate, endDate, capacity, minCapacity, price);
        return new Cohort(null, courseId, generation, recruitStartAt, recruitEndAt, startDate, endDate,
                capacity, minCapacity, 0, price, fundingType, CohortStatus.SCHEDULED);
    }

    private static void validate(int generation, LocalDateTime recruitStartAt, LocalDateTime recruitEndAt,
                                 LocalDate startDate, LocalDate endDate, int capacity, int minCapacity, long price) {
        if (generation <= 0) {
            throw invalid("기수 번호는 1 이상이어야 합니다.");
        }
        if (!recruitStartAt.isBefore(recruitEndAt)) {
            throw invalid("모집 시작은 모집 마감보다 앞서야 합니다.");
        }
        if (startDate.isAfter(endDate)) {
            throw invalid("개강일은 종강일보다 늦을 수 없습니다.");
        }
        if (capacity <= 0) {
            throw invalid("정원은 1명 이상이어야 합니다.");
        }
        if (minCapacity <= 0 || minCapacity > capacity) {
            throw invalid("최소 개강 인원은 1명 이상, 정원 이하여야 합니다.");
        }
        if (price < 0) {
            throw invalid("가격은 0원 이상이어야 합니다.");
        }
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.INVALID_INPUT, message);
    }

    /** 저장소가 id를 붙여 돌려줄 때 쓴다. */
    public Cohort withId(long id) {
        return new Cohort(id, courseId, generation, recruitStartAt, recruitEndAt, startDate, endDate,
                capacity, minCapacity, reservedCount, price, fundingType, status);
    }

    /**
     * 관리자 수정: 기간·정원·가격 등을 바꾼 새 기수를 돌려준다. 과정, 상태, 찬 자리 수는 그대로다.
     * 이미 찬 자리보다 정원을 줄일 수는 없다 (DB의 reserved_count <= capacity 제약).
     */
    public Cohort changeDetails(int generation, LocalDateTime recruitStartAt, LocalDateTime recruitEndAt,
                                LocalDate startDate, LocalDate endDate, int capacity, int minCapacity,
                                long price, FundingType fundingType) {
        validate(generation, recruitStartAt, recruitEndAt, startDate, endDate, capacity, minCapacity, price);
        if (capacity < reservedCount) {
            throw invalid("정원은 이미 찬 자리(" + reservedCount + "명)보다 적을 수 없습니다.");
        }
        return new Cohort(id, courseId, generation, recruitStartAt, recruitEndAt, startDate, endDate,
                capacity, minCapacity, reservedCount, price, fundingType, status);
    }

    /**
     * 관리자 상태 변경 (FR-ADM-03). 한 단계씩 앞으로만 갈 수 있다.
     * SCHEDULED → RECRUITING → CLOSED → IN_PROGRESS → FINISHED
     * 폐강(CANCELED)은 2차의 폐강 배치가 처리하므로 여기서는 허용하지 않는다.
     */
    public Cohort changeStatus(CohortStatus target) {
        if (nextStatus() != target) {
            throw new BusinessException(ErrorCode.INVALID_COHORT_STATUS,
                    status + "에서 " + target + "(으)로 바꿀 수 없습니다.");
        }
        return new Cohort(id, courseId, generation, recruitStartAt, recruitEndAt, startDate, endDate,
                capacity, minCapacity, reservedCount, price, fundingType, target);
    }

    /** 지금 상태에서 바꿀 수 있는 다음 상태. 더 갈 곳이 없으면 null */
    public CohortStatus nextStatus() {
        return switch (status) {
            case SCHEDULED -> CohortStatus.RECRUITING;
            case RECRUITING -> CohortStatus.CLOSED;
            case CLOSED -> CohortStatus.IN_PROGRESS;
            case IN_PROGRESS -> CohortStatus.FINISHED;
            case FINISHED, CANCELED -> null;
        };
    }

    /**
     * 시작 데이터용: 모집 상태와 이미 찬 자리를 정해 둔 기수를 만든다.
     * 실제 서비스에서는 상태 변경(관리자)과 정원 선점(결제)으로만 바뀐다. DB를 붙이면 지운다.
     */
    public Cohort withSampleState(CohortStatus status, int reservedCount) {
        if (reservedCount < 0 || reservedCount > capacity) {
            throw invalid("찬 자리는 0 이상, 정원 이하여야 합니다.");
        }
        return new Cohort(id, courseId, generation, recruitStartAt, recruitEndAt, startDate, endDate,
                capacity, minCapacity, reservedCount, price, fundingType, status);
    }

    /** 남은 자리 = 정원 - (선점 중 + 결제 완료) */
    public int remainingSeats() {
        return capacity - reservedCount;
    }

    public Long getId() {
        return id;
    }

    public long getCourseId() {
        return courseId;
    }

    public int getGeneration() {
        return generation;
    }

    public LocalDateTime getRecruitStartAt() {
        return recruitStartAt;
    }

    public LocalDateTime getRecruitEndAt() {
        return recruitEndAt;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getMinCapacity() {
        return minCapacity;
    }

    public int getReservedCount() {
        return reservedCount;
    }

    public long getPrice() {
        return price;
    }

    public FundingType getFundingType() {
        return fundingType;
    }

    public CohortStatus getStatus() {
        return status;
    }
}
