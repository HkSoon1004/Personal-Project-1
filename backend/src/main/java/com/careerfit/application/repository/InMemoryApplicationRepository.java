package com.careerfit.application.repository;

import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 메모리 저장소. 서버를 재시작하면 지원서가 모두 사라진다.
 * 같은 회원이 같은 기수에 동시에 두 번 지원해도 하나만 저장되도록 모든 메서드를 synchronized로 묶었다.
 * (DB를 붙이면 이 역할을 유니크 제약이 맡는다)
 */
public class InMemoryApplicationRepository implements ApplicationRepository {

    /** 최근에 지원한 순 (지원 시각이 같으면 나중에 저장된 것이 먼저) */
    private static final Comparator<CohortApplication> NEWEST_FIRST =
            Comparator.comparing(CohortApplication::getCreatedAt)
                    .thenComparing(CohortApplication::getId)
                    .reversed();

    private final Map<Long, CohortApplication> applicationsById = new HashMap<>();
    private long sequence = 0;

    @Override
    public synchronized CohortApplication save(CohortApplication application) {
        if (existsByMemberIdAndCohortId(application.getMemberId(), application.getCohortId())) {
            throw new BusinessException(ErrorCode.DUPLICATE_APPLICATION);
        }
        CohortApplication saved = application.withId(++sequence);
        applicationsById.put(saved.getId(), saved);
        return saved;
    }

    @Override
    public synchronized CohortApplication update(CohortApplication application) {
        if (!applicationsById.containsKey(application.getId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "지원서를 찾을 수 없습니다.");
        }
        applicationsById.put(application.getId(), application);
        return application;
    }

    @Override
    public synchronized boolean updateIfStatus(CohortApplication application, ApplicationStatus expected) {
        CohortApplication stored = applicationsById.get(application.getId());
        if (stored == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "지원서를 찾을 수 없습니다.");
        }
        if (stored.getStatus() != expected) {
            return false;
        }
        applicationsById.put(application.getId(), application);
        return true;
    }

    @Override
    public synchronized List<CohortApplication> findAcceptedDueBefore(LocalDateTime time) {
        return applicationsById.values().stream()
                .filter(app -> app.getStatus() == ApplicationStatus.ACCEPTED)
                .filter(app -> app.getPaymentDueAt() != null && !app.getPaymentDueAt().isAfter(time))
                .toList();
    }

    @Override
    public synchronized Optional<CohortApplication> findById(long id) {
        return Optional.ofNullable(applicationsById.get(id));
    }

    @Override
    public synchronized boolean existsByMemberIdAndCohortId(long memberId, long cohortId) {
        return applicationsById.values().stream()
                .anyMatch(app -> app.getMemberId() == memberId && app.getCohortId() == cohortId);
    }

    @Override
    public synchronized List<CohortApplication> findByMemberId(long memberId) {
        return applicationsById.values().stream()
                .filter(app -> app.getMemberId() == memberId)
                .sorted(NEWEST_FIRST)
                .toList();
    }

    @Override
    public synchronized long countByStatus(ApplicationStatus status) {
        return applicationsById.values().stream().filter(app -> app.getStatus() == status).count();
    }

    @Override
    public synchronized List<CohortApplication> findByCohortId(long cohortId) {
        return applicationsById.values().stream()
                .filter(app -> app.getCohortId() == cohortId)
                .sorted(NEWEST_FIRST)
                .toList();
    }
}
