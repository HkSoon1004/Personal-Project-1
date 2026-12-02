package com.careerfit.member.repository;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.member.domain.Member;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 메모리 저장소. 서버를 재시작하면 가입한 회원이 모두 사라진다.
 * 같은 아이디로 동시에 가입해도 한 명만 저장되도록 모든 메서드를 synchronized로 묶었다.
 * (DB를 붙이면 이 역할을 유니크 제약이 맡는다)
 */
public class InMemoryMemberRepository implements MemberRepository {

    private final Map<Long, Member> membersById = new HashMap<>();
    private long sequence = 0;

    @Override
    public synchronized Member save(Member member) {
        if (existsByLoginId(member.getLoginId())) {
            throw new BusinessException(ErrorCode.DUPLICATE_LOGIN_ID);
        }
        if (existsByEmail(member.getEmail())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        Member saved = member.withId(++sequence);
        membersById.put(saved.getId(), saved);
        return saved;
    }

    @Override
    public synchronized Member update(Member member) {
        if (!membersById.containsKey(member.getId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "회원을 찾을 수 없습니다.");
        }
        membersById.put(member.getId(), member);
        return member;
    }

    @Override
    public synchronized Optional<Member> findById(long id) {
        return Optional.ofNullable(membersById.get(id));
    }

    @Override
    public synchronized Optional<Member> findByLoginId(String loginId) {
        return membersById.values().stream()
                .filter(member -> member.getLoginId().equals(loginId))
                .findFirst();
    }

    @Override
    public synchronized boolean existsByLoginId(String loginId) {
        return findByLoginId(loginId).isPresent();
    }

    @Override
    public synchronized boolean existsByEmail(String email) {
        return membersById.values().stream().anyMatch(member -> member.getEmail().equals(email));
    }
}
