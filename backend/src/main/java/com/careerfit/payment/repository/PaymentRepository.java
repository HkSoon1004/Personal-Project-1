package com.careerfit.payment.repository;

import com.careerfit.payment.domain.Payment;
import java.util.List;
import java.util.Optional;

/** 결제 저장소. 지금은 메모리 구현을 쓰고, DB를 붙일 때 JDBC 구현으로 바꾼다. */
public interface PaymentRepository {

    /** 새 결제를 저장하고 id가 붙은 결제를 돌려준다. 주문 번호가 겹치면 오류 (DB의 uk_payment_order_id). */
    Payment save(Payment payment);

    /** 이미 저장된 결제를 바꾼 내용으로 덮어쓴다. */
    Payment update(Payment payment);

    Optional<Payment> findById(long id);

    Optional<Payment> findByOrderId(String orderId);

    /** 지원서의 결제 시도 목록. 최근 순. */
    List<Payment> findByApplicationId(long applicationId);
}
