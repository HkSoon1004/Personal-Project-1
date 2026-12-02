package com.careerfit.cohort.repository;

import com.careerfit.cohort.domain.Cohort;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 메모리 저장소. 서버를 재시작하면 등록한 기수가 사라진다. */
public class InMemoryCohortRepository implements CohortRepository {

    private final Map<Long, Cohort> cohortsById = new HashMap<>();
    private long sequence = 0;

    @Override
    public synchronized Cohort save(Cohort cohort) {
        boolean duplicated = cohortsById.values().stream()
                .anyMatch(saved -> saved.getCourseId() == cohort.getCourseId()
                        && saved.getGeneration() == cohort.getGeneration());
        if (duplicated) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "이 과정에 이미 같은 기수 번호가 있습니다.");
        }
        Cohort saved = cohort.withId(++sequence);
        cohortsById.put(saved.getId(), saved);
        return saved;
    }

    @Override
    public synchronized Optional<Cohort> findById(long id) {
        return Optional.ofNullable(cohortsById.get(id));
    }

    @Override
    public synchronized List<Cohort> findByCourseIds(Collection<Long> courseIds) {
        return cohortsById.values().stream()
                .filter(cohort -> courseIds.contains(cohort.getCourseId()))
                .sorted(Comparator.comparingLong(Cohort::getCourseId).thenComparingInt(Cohort::getGeneration))
                .toList();
    }
}
