package com.careerfit.payment.repository;

import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentStatus;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 결제 저장소. 지금은 메모리 구현을 쓰고, DB를 붙일 때 JDBC 구현으로 바꾼다. */
public interface PaymentRepository {

    /** 새 결제를 저장하고 id가 붙은 결제를 돌려준다. 주문 번호가 겹치면 오류 (DB의 uk_payment_order_id). */
    Payment save(Payment payment);

    /** 이미 저장된 결제를 바꾼 내용으로 덮어쓴다. */
    Payment update(Payment payment);

    /**
     * 저장된 결제의 상태가 expected일 때만 덮어쓴다. 바꿨으면 true, 그사이 다른 요청이 상태를 바꿨으면 false.
     * DB의 "UPDATE payment SET ... WHERE id = ? AND status = ?"와 같은 역할이다 (db-design.md 8.2).
     * 자리 반환은 이 메서드가 true를 돌려줬을 때만 한다. 그래야 같은 자리를 두 번 반환하지 않는다.
     */
    boolean updateIfStatus(Payment payment, PaymentStatus expected);

    Optional<Payment> findById(long id);

    /** 선점 중(READY)이고 선점 만료 시각이 time 이전(같은 시각 포함)인 결제 (선점 만료 스케줄러) */
    List<Payment> findExpiredReservations(LocalDateTime time);

    Optional<Payment> findByOrderId(String orderId);

    /** 지원서의 결제 시도 목록. 최근 순. */
    List<Payment> findByApplicationId(long applicationId);

    /** 상태가 statuses 중 하나인 결제 (관리자 결제 현황). 최근 순. */
    List<Payment> findByStatusIn(Collection<PaymentStatus> statuses);
}
