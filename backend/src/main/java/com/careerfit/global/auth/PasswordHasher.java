package com.careerfit.global.auth;

/** 비밀번호 해시. 원문 비밀번호는 저장하지 않고 해시만 저장한다. */
public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String passwordHash);
}
