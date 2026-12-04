package com.careerfit.refund.repository;

import com.careerfit.refund.domain.Refund;
import com.careerfit.refund.domain.RefundStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 환불 저장소. 지금은 메모리 구현을 쓰고, DB를 붙일 때 JDBC 구현으로 바꾼다. */
public interface RefundRepository {

    Refund save(Refund refund);

    Refund update(Refund refund);

    Optional<Refund> findById(long id);

    /** 상태가 status인 환불 (재시도 스케줄러). 오래된 순. */
    List<Refund> findByStatus(RefundStatus status);

    /** 결제의 환불 기록. 최근 순. */
    List<Refund> findByPaymentId(long paymentId);

    /** time 이후에 요청된 환불 수 (관리자 대시보드 "이번 주 환불 요청") */
    long countRequestedSince(LocalDateTime time);
}
