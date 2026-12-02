package com.careerfit.application.repository;

import com.careerfit.application.domain.CohortApplication;
import java.util.List;
import java.util.Optional;

/** 지원서 저장소. 지금은 메모리 구현을 쓰고, DB를 붙일 때 JDBC 구현으로 바꾼다. */
public interface ApplicationRepository {

    /**
     * 새 지원서를 저장하고 id가 붙은 지원서를 돌려준다.
     * 같은 회원이 같은 기수에 이미 지원했으면 409 DUPLICATE_APPLICATION
     * (DB의 uk_application_member_id_cohort_id와 같은 역할. 취소한 지원서도 포함한다).
     */
    CohortApplication save(CohortApplication application);

    /** 이미 저장된 지원서를 바꾼 내용으로 덮어쓴다. 없는 지원서면 NOT_FOUND. */
    CohortApplication update(CohortApplication application);

    Optional<CohortApplication> findById(long id);

    boolean existsByMemberIdAndCohortId(long memberId, long cohortId);

    /** 회원의 지원서 목록. 최근에 지원한 순. */
    List<CohortApplication> findByMemberId(long memberId);

    /** 기수의 지원서 목록 (관리자 심사). 최근에 지원한 순. */
    List<CohortApplication> findByCohortId(long cohortId);
}
