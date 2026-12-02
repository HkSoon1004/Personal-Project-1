package com.careerfit.member.domain;

import com.careerfit.global.auth.Role;
import java.time.LocalDateTime;

/**
 * 회원 (member 테이블). setter 없이 생성 시점에 모든 값을 정한다.
 * 입력값 검증은 요청 DTO(SignupRequest)가 MemberFields로 먼저 끝낸다.
 */
public class Member {

    private final Long id;
    private final String loginId;
    private final String email;
    private final String passwordHash;
    private final String name;
    private final String phone;
    private final String zipCode;
    private final String address;
    private final String addressDetail;
    private final Role role;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    private Member(Long id, String loginId, String email, String passwordHash, String name, String phone,
                   String zipCode, String address, String addressDetail, Role role,
                   LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.loginId = loginId;
        this.email = email;
        this.passwordHash = passwordHash;
        this.name = name;
        this.phone = phone;
        this.zipCode = zipCode;
        this.address = address;
        this.addressDetail = addressDetail;
        this.role = role;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /** 회원가입으로 만드는 새 회원. 권한은 항상 USER다. */
    public static Member signUp(String loginId, String email, String passwordHash, String name, String phone,
                                String zipCode, String address, String addressDetail, LocalDateTime now) {
        return new Member(null, loginId, email, passwordHash, name, phone, zipCode, address, addressDetail,
                Role.USER, now, now);
    }

    /**
     * 서버 시작 시 환경 변수로 만드는 관리자. 권한은 ADMIN이다.
     * 관리자는 지원·결제를 하지 않으므로 연락처·주소는 의미 없는 고정값으로 채운다. (DB의 NOT NULL 컬럼을 채우기 위함)
     */
    public static Member admin(String loginId, String passwordHash, LocalDateTime now) {
        return new Member(null, loginId, loginId + "@admin.careerfit.local", passwordHash, "관리자", "00000000000",
                "00000", "관리자 계정", null, Role.ADMIN, now, now);
    }

    /**
     * 내 정보 수정 (FR-MEM-04). 이름·연락처·주소만 바꾼 새 회원을 돌려준다.
     * 아이디·이메일·비밀번호·권한·가입 시각은 그대로 두고, 수정 시각만 now로 바꾼다.
     */
    public Member changeProfile(String name, String phone, String zipCode, String address, String addressDetail,
                                LocalDateTime now) {
        return new Member(id, loginId, email, passwordHash, name, phone, zipCode, address, addressDetail,
                role, createdAt, now);
    }

    /** 저장소가 id를 붙여 돌려줄 때 쓴다. */
    public Member withId(long id) {
        return new Member(id, loginId, email, passwordHash, name, phone, zipCode, address, addressDetail,
                role, createdAt, updatedAt);
    }

    public Long getId() {
        return id;
    }

    public String getLoginId() {
        return loginId;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getZipCode() {
        return zipCode;
    }

    public String getAddress() {
        return address;
    }

    public String getAddressDetail() {
        return addressDetail;
    }

    public Role getRole() {
        return role;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
