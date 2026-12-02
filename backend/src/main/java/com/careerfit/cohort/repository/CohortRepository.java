package com.careerfit.cohort.repository;

import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 기수 저장소. 지금은 메모리 구현을 쓰고, DB를 붙일 때 JDBC 구현으로 바꾼다. */
public interface CohortRepository {

    /**
     * 새 기수를 저장하고 id가 붙은 기수를 돌려준다.
     * 같은 과정에 같은 기수 번호가 이미 있으면 409 DUPLICATE_COHORT_GENERATION (DB의 uk_cohort_course_id_generation과 같은 역할).
     */
    Cohort save(Cohort cohort);

    /** 이미 저장된 기수를 바꾼 값으로 덮어쓴다. 기수 번호 중복은 save와 같이 막는다. */
    Cohort update(Cohort cohort);

    Optional<Cohort> findById(long id);

    /**
     * 여러 과정의 기수를 한 번에 가져온다. 과정 id, 기수 번호 순으로 정렬한다.
     * 과정마다 따로 조회하면 과정 수만큼 쿼리가 나가므로(N+1 문제) 목록 화면에서는 이 메서드를 쓴다.
     */
    List<Cohort> findByCourseIds(Collection<Long> courseIds);

    /**
     * 관리자 기수 목록. 과정 id, 기수 번호 순.
     *
     * @param courseId null이면 모든 과정
     * @param status   null이면 모든 상태
     */
    List<Cohort> search(Long courseId, CohortStatus status);
}
