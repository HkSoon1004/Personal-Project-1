package com.careerfit.refund.repository;

import com.careerfit.refund.domain.Refund;
import java.time.LocalDateTime;
import java.util.List;

/** 환불 저장소. 지금은 메모리 구현을 쓰고, DB를 붙일 때 JDBC 구현으로 바꾼다. */
public interface RefundRepository {

    Refund save(Refund refund);

    Refund update(Refund refund);

    /** 결제의 환불 기록. 최근 순. */
    List<Refund> findByPaymentId(long paymentId);

    /** time 이후에 요청된 환불 수 (관리자 대시보드 "이번 주 환불 요청") */
    long countRequestedSince(LocalDateTime time);
}
