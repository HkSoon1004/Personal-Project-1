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

    /**
     * 이미 저장된 기수를 바꾼 값으로 덮어쓴다. 기수 번호 중복은 save와 같이 막는다.
     * 찬 자리 수(reservedCount)는 바꾸지 않는다. 자리는 reserveSeat / releaseSeat로만 바뀐다.
     */
    Cohort update(Cohort cohort);

    /**
     * 자리 하나를 원자적으로 선점한다 (CLAUDE.md 도메인 규칙 3).
     * 여러 요청이 동시에 와도 정원을 넘지 않는다.
     *
     * @return 선점했으면 true, 남은 자리가 없으면 false (DB의 "영향받은 행 수가 0"에 해당)
     */
    boolean reserveSeat(long cohortId);

    /**
     * 저장된 기수의 상태가 expected일 때만 상태를 바꾼다. 바꿨으면 true, 그사이 관리자가 상태를 바꿨으면 false.
     * DB의 "UPDATE cohort SET status = ? WHERE id = ? AND status = ?"와 같은 역할이다. 찬 자리 수는 건드리지 않는다.
     */
    boolean updateStatusIf(Cohort changed, CohortStatus expected);

    /** 자리 하나를 반환한다. 호출하는 쪽은 결제 상태가 실제로 바뀌었을 때만 부른다 (db-design.md 8.2). */
    void releaseSeat(long cohortId);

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
