package com.careerfit.payment.repository;

import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentStatus;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 메모리 저장소. 서버를 재시작하면 결제 기록이 모두 사라진다. */
public class InMemoryPaymentRepository implements PaymentRepository {

    private static final Comparator<Payment> NEWEST_FIRST =
            Comparator.comparing(Payment::getCreatedAt).thenComparing(Payment::getId).reversed();

    private final Map<Long, Payment> paymentsById = new HashMap<>();
    private long sequence = 0;

    @Override
    public synchronized Payment save(Payment payment) {
        if (findByOrderId(payment.getOrderId()).isPresent()) {
            throw new IllegalStateException("이미 있는 주문 번호입니다: " + payment.getOrderId());
        }
        Payment saved = payment.withId(++sequence);
        paymentsById.put(saved.getId(), saved);
        return saved;
    }

    @Override
    public synchronized Payment update(Payment payment) {
        if (!paymentsById.containsKey(payment.getId())) {
            throw new IllegalStateException("저장되지 않은 결제입니다: " + payment.getId());
        }
        paymentsById.put(payment.getId(), payment);
        return payment;
    }

    @Override
    public synchronized boolean updateIfStatus(Payment payment, PaymentStatus expected) {
        Payment stored = paymentsById.get(payment.getId());
        if (stored == null) {
            throw new IllegalStateException("저장되지 않은 결제입니다: " + payment.getId());
        }
        if (stored.getStatus() != expected) {
            return false;
        }
        paymentsById.put(payment.getId(), payment);
        return true;
    }

    @Override
    public synchronized List<Payment> findExpiredReservations(LocalDateTime time) {
        return paymentsById.values().stream()
                .filter(payment -> payment.getStatus() == PaymentStatus.READY)
                .filter(payment -> !payment.getReservedUntil().isAfter(time))
                .toList();
    }

    @Override
    public synchronized Optional<Payment> findById(long id) {
        return Optional.ofNullable(paymentsById.get(id));
    }

    @Override
    public synchronized Optional<Payment> findByOrderId(String orderId) {
        return paymentsById.values().stream()
                .filter(payment -> payment.getOrderId().equals(orderId))
                .findFirst();
    }

    @Override
    public synchronized List<Payment> findByStatusIn(Collection<PaymentStatus> statuses) {
        return paymentsById.values().stream()
                .filter(payment -> statuses.contains(payment.getStatus()))
                .sorted(NEWEST_FIRST)
                .toList();
    }

    @Override
    public synchronized List<Payment> findByApplicationId(long applicationId) {
        return paymentsById.values().stream()
                .filter(payment -> payment.getApplicationId() == applicationId)
                .sorted(NEWEST_FIRST)
                .toList();
    }
}
