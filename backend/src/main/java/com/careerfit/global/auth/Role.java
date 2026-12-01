package com.careerfit.global.auth;

/** 회원 권한 (member.role). 수강생은 별도 권한이 아니라 결제 완료된 지원서를 가진 USER다. */
public enum Role {
    USER,
    ADMIN
}
