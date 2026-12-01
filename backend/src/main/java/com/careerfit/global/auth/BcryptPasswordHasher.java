package com.careerfit.global.auth;

import at.favre.lib.crypto.bcrypt.BCrypt;

/**
 * BCrypt 구현. cost가 1 오를 때마다 계산 시간이 2배가 된다.
 * 운영은 10, 테스트는 빠르게 돌도록 4를 쓴다.
 */
public class BcryptPasswordHasher implements PasswordHasher {

    public static final int DEFAULT_COST = 10;

    private final int cost;

    public BcryptPasswordHasher(int cost) {
        this.cost = cost;
    }

    @Override
    public String hash(String rawPassword) {
        return BCrypt.withDefaults().hashToString(cost, rawPassword.toCharArray());
    }

    @Override
    public boolean matches(String rawPassword, String passwordHash) {
        return BCrypt.verifyer().verify(rawPassword.toCharArray(), passwordHash).verified;
    }
}
