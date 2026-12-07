package com.careerfit.cohort.domain;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 기수 (cohort 테이블). "백엔드 12기"처럼 실제로 모집·결제되는 단위다.
 * 커리어핏의 모든 과정은 국비지원(내일배움카드) 과정이라 기수마다 국비/자비를 나누지 않는다. (2026-12-02)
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
    /** 정가 (원) */
    private final long price;
    /** 얼리버드 가격 (원, FR-EXT-02). 없으면 null. 있으면 정가보다 싸다 */
    private final Long earlyBirdPrice;
    /** 얼리버드 마감 시각. 이 시각 전에 결제를 시작하면 얼리버드 가격이다. earlyBirdPrice와 함께 있거나 함께 없다 */
    private final LocalDateTime earlyBirdEndAt;
    private final CohortStatus status;

    private Cohort(Long id, long courseId, int generation, LocalDateTime recruitStartAt, LocalDateTime recruitEndAt,
                   LocalDate startDate, LocalDate endDate, int capacity, int minCapacity, int reservedCount,
                   long price, Long earlyBirdPrice, LocalDateTime earlyBirdEndAt, CohortStatus status) {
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
        this.earlyBirdPrice = earlyBirdPrice;
        this.earlyBirdEndAt = earlyBirdEndAt;
        this.status = status;
    }

    /** 새 기수 (얼리버드 없음) */
    public static Cohort register(long courseId, int generation, LocalDateTime recruitStartAt,
                                  LocalDateTime recruitEndAt, LocalDate startDate, LocalDate endDate,
                                  int capacity, int minCapacity, long price) {
        return register(courseId, generation, recruitStartAt, recruitEndAt, startDate, endDate, capacity,
                minCapacity, price, null, null);
    }

    /** 새 기수. 아직 아무도 자리를 잡지 않았고(reservedCount 0), 상태는 모집 전(SCHEDULED)이다. */
    public static Cohort register(long courseId, int generation, LocalDateTime recruitStartAt,
                                  LocalDateTime recruitEndAt, LocalDate startDate, LocalDate endDate,
                                  int capacity, int minCapacity, long price,
                                  Long earlyBirdPrice, LocalDateTime earlyBirdEndAt) {
        validate(generation, recruitStartAt, recruitEndAt, startDate, endDate, capacity, minCapacity, price,
                earlyBirdPrice, earlyBirdEndAt);
        return new Cohort(null, courseId, generation, recruitStartAt, recruitEndAt, startDate, endDate,
                capacity, minCapacity, 0, price, earlyBirdPrice, earlyBirdEndAt, CohortStatus.SCHEDULED);
    }

    private static void validate(int generation, LocalDateTime recruitStartAt, LocalDateTime recruitEndAt,
                                 LocalDate startDate, LocalDate endDate, int capacity, int minCapacity, long price,
                                 Long earlyBirdPrice, LocalDateTime earlyBirdEndAt) {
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
        if ((earlyBirdPrice == null) != (earlyBirdEndAt == null)) {
            throw invalid("얼리버드 가격과 얼리버드 마감 시각은 함께 입력해 주세요.");
        }
        if (earlyBirdPrice != null) {
            if (earlyBirdPrice <= 0 || earlyBirdPrice >= price) {
                throw invalid("얼리버드 가격은 0원보다 크고 정가보다 낮아야 합니다.");
            }
            if (!earlyBirdEndAt.isAfter(recruitStartAt)) {
                throw invalid("얼리버드 마감은 모집 시작보다 뒤여야 합니다.");
            }
        }
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.INVALID_INPUT, message);
    }

    /** 저장소가 id를 붙여 돌려줄 때 쓴다. */
    public Cohort withId(long id) {
        return new Cohort(id, courseId, generation, recruitStartAt, recruitEndAt, startDate, endDate,
                capacity, minCapacity, reservedCount, price, earlyBirdPrice, earlyBirdEndAt, status);
    }

    /** 관리자 수정 (얼리버드 없음) */
    public Cohort changeDetails(int generation, LocalDateTime recruitStartAt, LocalDateTime recruitEndAt,
                                LocalDate startDate, LocalDate endDate, int capacity, int minCapacity,
                                long price) {
        return changeDetails(generation, recruitStartAt, recruitEndAt, startDate, endDate, capacity, minCapacity,
                price, null, null);
    }

    /**
     * 관리자 수정: 기간·정원·가격 등을 바꾼 새 기수를 돌려준다. 과정, 상태, 찬 자리 수는 그대로다.
     * 이미 찬 자리보다 정원을 줄일 수는 없다 (DB의 reserved_count <= capacity 제약).
     * 가격을 바꿔도 이미 결제 준비·승인된 결제의 금액은 그대로다 (결제 금액은 결제 준비 때 정해진다).
     */
    public Cohort changeDetails(int generation, LocalDateTime recruitStartAt, LocalDateTime recruitEndAt,
                                LocalDate startDate, LocalDate endDate, int capacity, int minCapacity,
                                long price, Long earlyBirdPrice, LocalDateTime earlyBirdEndAt) {
        validate(generation, recruitStartAt, recruitEndAt, startDate, endDate, capacity, minCapacity, price,
                earlyBirdPrice, earlyBirdEndAt);
        if (capacity < reservedCount) {
            throw invalid("정원은 이미 찬 자리(" + reservedCount + "명)보다 적을 수 없습니다.");
        }
        return new Cohort(id, courseId, generation, recruitStartAt, recruitEndAt, startDate, endDate,
                capacity, minCapacity, reservedCount, price, earlyBirdPrice, earlyBirdEndAt, status);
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
        return withStatus(target);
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
     * 폐강 배치가 확인할 기수인지 (FR-EXT-04): 모집 마감 시각이 지났고 아직 개강 전(모집 중·모집 마감)인 기수.
     * 모집 중 상태로 마감 시각이 지난 기수도 포함한다 (관리자가 상태를 바꾸지 않았을 수 있다).
     */
    public boolean isRecruitEndedBeforeStart(LocalDateTime now) {
        return (status == CohortStatus.RECRUITING || status == CohortStatus.CLOSED) && !now.isBefore(recruitEndAt);
    }

    /** 확정 인원이 최소 개강 인원보다 적은지 */
    public boolean isBelowMinCapacity(int confirmedCount) {
        return confirmedCount < minCapacity;
    }

    /**
     * 폐강 (FR-EXT-04). 개강 전(모집 중·모집 마감)인 기수만 폐강할 수 있다.
     * 관리자 상태 변경(changeStatus)으로는 갈 수 없고, 폐강 배치만 부른다.
     */
    public Cohort cancel() {
        if (status != CohortStatus.RECRUITING && status != CohortStatus.CLOSED) {
            throw new BusinessException(ErrorCode.INVALID_COHORT_STATUS, status + "인 기수는 폐강할 수 없습니다.");
        }
        return withStatus(CohortStatus.CANCELED);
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
                capacity, minCapacity, reservedCount, price, earlyBirdPrice, earlyBirdEndAt, status);
    }

    /**
     * 자리 하나 선점 (결제 준비, FR-PAY-02). 남은 자리가 없으면 409 COHORT_FULL.
     * DB를 붙이면 "UPDATE cohort SET reserved_count = reserved_count + 1 WHERE id = ? AND reserved_count < capacity"
     * 한 문장이 이 검사와 증가를 함께 한다. 메모리 저장소는 이 메서드를 synchronized 안에서 부른다.
     */
    public Cohort reserveSeat() {
        if (remainingSeats() <= 0) {
            throw new BusinessException(ErrorCode.COHORT_FULL);
        }
        return withReservedCount(reservedCount + 1);
    }

    /** 자리 하나 반환 (결제 실패·선점 만료·환불). 찬 자리가 없는데 반환하면 계산이 틀린 것이므로 오류다. */
    public Cohort releaseSeat() {
        if (reservedCount <= 0) {
            throw new IllegalStateException("반환할 자리가 없습니다. (기수 id " + id + ")");
        }
        return withReservedCount(reservedCount - 1);
    }

    /**
     * 관리자 수정본을 저장할 때, 찬 자리 수는 저장소에 있는 최신 값(stored)을 따른다.
     * 관리자가 화면을 여는 사이에 결제로 자리가 바뀌었을 수 있기 때문이다.
     * (DB의 수정 UPDATE 문이 reserved_count 컬럼을 건드리지 않는 것과 같다)
     */
    public Cohort keepingSeatsOf(Cohort stored) {
        if (capacity < stored.reservedCount) {
            throw invalid("정원은 이미 찬 자리(" + stored.reservedCount + "명)보다 적을 수 없습니다.");
        }
        return withReservedCount(stored.reservedCount);
    }

    private Cohort withReservedCount(int reservedCount) {
        return new Cohort(id, courseId, generation, recruitStartAt, recruitEndAt, startDate, endDate,
                capacity, minCapacity, reservedCount, price, earlyBirdPrice, earlyBirdEndAt, status);
    }

    private Cohort withStatus(CohortStatus status) {
        return new Cohort(id, courseId, generation, recruitStartAt, recruitEndAt, startDate, endDate,
                capacity, minCapacity, reservedCount, price, earlyBirdPrice, earlyBirdEndAt, status);
    }

    /** 남은 자리 = 정원 - (선점 중 + 결제 완료) */
    public int remainingSeats() {
        return capacity - reservedCount;
    }

    /** 지금 얼리버드 기간인지. 마감 시각 정각부터는 정가다. */
    public boolean isEarlyBird(LocalDateTime now) {
        return earlyBirdPrice != null && now.isBefore(earlyBirdEndAt);
    }

    /** 지금 결제하면 적용되는 수강료 (FR-EXT-02): 얼리버드 기간이면 얼리버드 가격, 아니면 정가. 쿠폰 할인 전이다. */
    public long priceAt(LocalDateTime now) {
        return isEarlyBird(now) ? earlyBirdPrice : price;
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

    public Long getEarlyBirdPrice() {
        return earlyBirdPrice;
    }

    public LocalDateTime getEarlyBirdEndAt() {
        return earlyBirdEndAt;
    }

    public CohortStatus getStatus() {
        return status;
    }
}
