package com.careerfit.refund.repository;

import com.careerfit.refund.domain.Refund;
import com.careerfit.refund.domain.RefundStatus;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Map;

/** 메모리 저장소. 서버를 재시작하면 환불 기록이 모두 사라진다. */
public class InMemoryRefundRepository implements RefundRepository {

    private static final Comparator<Refund> NEWEST_FIRST =
            Comparator.comparing(Refund::getCreatedAt).thenComparing(Refund::getId).reversed();

    private final Map<Long, Refund> refundsById = new HashMap<>();
    private long sequence = 0;

    @Override
    public synchronized Refund save(Refund refund) {
        Refund saved = refund.withId(++sequence);
        refundsById.put(saved.getId(), saved);
        return saved;
    }

    @Override
    public synchronized Refund update(Refund refund) {
        if (!refundsById.containsKey(refund.getId())) {
            throw new IllegalStateException("저장되지 않은 환불입니다: " + refund.getId());
        }
        refundsById.put(refund.getId(), refund);
        return refund;
    }

    @Override
    public synchronized Optional<Refund> findById(long id) {
        return Optional.ofNullable(refundsById.get(id));
    }

    @Override
    public synchronized List<Refund> findByStatus(RefundStatus status) {
        return refundsById.values().stream()
                .filter(refund -> refund.getStatus() == status)
                .sorted(Comparator.comparing(Refund::getId))
                .toList();
    }

    @Override
    public synchronized long countRequestedSince(LocalDateTime time) {
        return refundsById.values().stream().filter(refund -> !refund.getCreatedAt().isBefore(time)).count();
    }

    @Override
    public synchronized List<Refund> findByPaymentId(long paymentId) {
        return refundsById.values().stream()
                .filter(refund -> refund.getPaymentId() == paymentId)
                .sorted(NEWEST_FIRST)
                .toList();
    }
}
