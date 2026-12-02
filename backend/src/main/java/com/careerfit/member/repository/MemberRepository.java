package com.careerfit.member.repository;

import com.careerfit.member.domain.Member;
import java.util.Optional;

/** 회원 저장소. 지금은 메모리 구현을 쓰고, DB를 붙일 때 JDBC 구현으로 바꾼다. */
public interface MemberRepository {

    /**
     * 새 회원을 저장하고 id가 붙은 회원을 돌려준다.
     * 아이디·이메일이 이미 있으면 DUPLICATE_LOGIN_ID / DUPLICATE_EMAIL (DB의 유니크 제약과 같은 역할).
     */
    Member save(Member member);

    /** 이미 저장된 회원을 바꾼 내용으로 덮어쓴다. 없는 회원이면 NOT_FOUND. */
    Member update(Member member);

    Optional<Member> findById(long id);

    Optional<Member> findByLoginId(String loginId);

    boolean existsByLoginId(String loginId);

    boolean existsByEmail(String email);
}
