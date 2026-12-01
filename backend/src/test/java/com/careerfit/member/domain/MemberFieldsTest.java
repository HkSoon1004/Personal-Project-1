package com.careerfit.member.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class MemberFieldsTest {

    @ParameterizedTest
    @ValueSource(strings = {"abcd", "user01", "abcdefghij0123456789"}) // 4자, 일반, 20자
    void 아이디는_영문_소문자와_숫자_4에서_20자다(String loginId) {
        assertThat(MemberFields.loginId(loginId)).isEqualTo(loginId);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "abcdefghij01234567890", "User01", "user_01", "유저아이디"}) // 3자, 21자, 대문자, 특수문자, 한글
    void 규칙에_맞지_않는_아이디는_거부한다(String loginId) {
        assertInvalid(() -> MemberFields.loginId(loginId));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void 빈_아이디는_거부한다(String loginId) {
        assertInvalid(() -> MemberFields.loginId(loginId));
    }

    @Test
    void 아이디_앞뒤_공백은_지운다() {
        assertThat(MemberFields.loginId("  user01 ")).isEqualTo("user01");
    }

    @ParameterizedTest
    @ValueSource(strings = {"abcdefg1", "Password123!", "a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1"}) // 8자, 일반, 64자
    void 비밀번호는_영문과_숫자를_섞은_8에서_64자다(String password) {
        assertThat(MemberFields.password(password)).isEqualTo(password);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "abcdef1",            // 7자
            "abcdefgh",           // 숫자 없음
            "12345678",           // 영문 없음
            "a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a1a" // 65자
    })
    void 규칙에_맞지_않는_비밀번호는_거부한다(String password) {
        assertInvalid(() -> MemberFields.password(password));
    }

    @Test
    void 비밀번호가_72바이트를_넘으면_거부한다() {
        // 한글은 UTF-8에서 한 글자가 3바이트다. 글자 수는 64자 이하여도 바이트 수로 걸러야 한다.
        assertThat(MemberFields.password("a1" + "가".repeat(23) + "1")).isNotNull(); // 3 + 69 = 72바이트 (통과)
        assertInvalid(() -> MemberFields.password("a1" + "가".repeat(24)));            // 2 + 72 = 74바이트 (거부)
    }

    @Test
    void 이메일은_소문자로_정리한다() {
        assertThat(MemberFields.email(" Name@Example.COM ")).isEqualTo("name@example.com");
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "name@", "name@example", "na me@example.com"})
    void 형식이_틀린_이메일은_거부한다(String email) {
        assertInvalid(() -> MemberFields.email(email));
    }

    @ParameterizedTest
    @ValueSource(strings = {"010-1234-5678", "01012345678", "010 1234 5678"})
    void 연락처는_숫자만_남긴다(String phone) {
        assertThat(MemberFields.phone(phone)).isEqualTo("01012345678");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1012345678", "010-1234", "010-1234-56789", "010-abcd-5678"})
    void 형식이_틀린_연락처는_거부한다(String phone) {
        assertInvalid(() -> MemberFields.phone(phone));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1234", "123456", "1234a"})
    void 우편번호는_숫자_5자리다(String zipCode) {
        assertInvalid(() -> MemberFields.zipCode(zipCode));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void 상세_주소가_비어_있으면_null로_저장한다(String addressDetail) {
        assertThat(MemberFields.addressDetail(addressDetail)).isNull();
    }

    private static void assertInvalid(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).errorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }
}
