package com.careerfit.global.http;

/** 경로마다 정하는 접근 권한. */
public enum Access {
    /** 누구나 (비회원 포함) */
    PUBLIC,
    /** 로그인한 회원. 아니면 401 UNAUTHORIZED */
    USER,
    /** 관리자. 비로그인은 401, USER는 403 FORBIDDEN */
    ADMIN
}
