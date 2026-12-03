package com.careerfit.global.lock;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * 번호(예: 지원서 id)별 잠금. 같은 번호의 작업은 한 번에 하나씩만 실행된다.
 *
 * 결제 준비·승인·환불이 같은 지원서에 대해 동시에 실행되지 않게 쓴다 (db-design.md 8.3).
 * DB를 붙이면 트랜잭션 안의 "SELECT ... FROM application WHERE id = ? FOR UPDATE"가 이 역할을 맡는다.
 *
 * synchronized 대신 ReentrantLock을 쓰는 이유: 잠근 채로 PG를 호출하는데, Java 21의 가상 스레드는
 * synchronized 안에서 기다리면 실제 스레드까지 붙잡아 두기 때문이다.
 */
public class KeyedLocks {

    private final ConcurrentHashMap<Long, ReentrantLock> locks = new ConcurrentHashMap<>();

    public <T> T withLock(long key, Supplier<T> work) {
        ReentrantLock lock = locks.computeIfAbsent(key, k -> new ReentrantLock());
        lock.lock();
        try {
            return work.get();
        } finally {
            lock.unlock();
        }
    }
}
