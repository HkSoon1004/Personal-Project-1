package com.careerfit.member.domain;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 회원 입력값 규칙. 각 메서드는 값을 검사하고 저장할 형태로 정리해서(앞뒤 공백 제거 등) 돌려준다.
 * 규칙에 맞지 않으면 INVALID_INPUT을 던진다. 회원가입과 중복확인이 같은 규칙을 쓰도록 한 곳에 모았다.
 */
public final class MemberFields {

    private static final Pattern LOGIN_ID = Pattern.compile("^[a-z0-9]{4,20}$");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern HAS_LETTER = Pattern.compile("[A-Za-z]");
    private static final Pattern HAS_DIGIT = Pattern.compile("[0-9]");
    private static final Pattern PHONE = Pattern.compile("^0\\d{8,10}$");
    private static final Pattern ZIP_CODE = Pattern.compile("^\\d{5}$");

    public static final int PASSWORD_MIN_LENGTH = 8;
    public static final int PASSWORD_MAX_LENGTH = 64;
    /** BCrypt는 72바이트까지만 비밀번호로 쓰고 나머지는 무시하므로 그 이상은 받지 않는다. */
    private static final int PASSWORD_MAX_BYTES = 72;

    private MemberFields() {
    }

    /** 영문 소문자·숫자 4~20자 */
    public static String loginId(String value) {
        String trimmed = required(value, "아이디");
        if (!LOGIN_ID.matcher(trimmed).matches()) {
            throw invalid("아이디는 영문 소문자, 숫자 4~20자로 입력해 주세요.");
        }
        return trimmed;
    }

    /** 영문과 숫자를 섞어 8~64자. 비밀번호는 공백도 그대로 쓰므로 trim하지 않는다. */
    public static String password(String value) {
        if (value == null || value.isEmpty()) {
            throw invalid("비밀번호를 입력해 주세요.");
        }
        if (value.length() < PASSWORD_MIN_LENGTH || value.length() > PASSWORD_MAX_LENGTH
                || value.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_BYTES) {
            throw invalid("비밀번호는 8~64자로 입력해 주세요.");
        }
        if (!HAS_LETTER.matcher(value).find() || !HAS_DIGIT.matcher(value).find()) {
            throw invalid("비밀번호는 영문과 숫자를 섞어 주세요.");
        }
        return value;
    }

    /** 대소문자만 다른 이메일을 같은 이메일로 보도록 소문자로 저장한다. */
    public static String email(String value) {
        String trimmed = required(value, "이메일").toLowerCase(Locale.ROOT);
        if (trimmed.length() > 255 || !EMAIL.matcher(trimmed).matches()) {
            throw invalid("이메일 형식이 올바르지 않습니다.");
        }
        return trimmed;
    }

    public static String name(String value) {
        String trimmed = required(value, "이름");
        if (trimmed.length() > 50) {
            throw invalid("이름은 50자 이하로 입력해 주세요.");
        }
        return trimmed;
    }

    /** "010-1234-5678" → "01012345678". 숫자만 저장한다. */
    public static String phone(String value) {
        String digits = required(value, "연락처").replaceAll("[\\s-]", "");
        if (!PHONE.matcher(digits).matches()) {
            throw invalid("연락처 형식이 올바르지 않습니다.");
        }
        return digits;
    }

    public static String zipCode(String value) {
        String trimmed = required(value, "우편번호");
        if (!ZIP_CODE.matcher(trimmed).matches()) {
            throw invalid("우편번호는 숫자 5자리로 입력해 주세요.");
        }
        return trimmed;
    }

    public static String address(String value) {
        String trimmed = required(value, "주소");
        if (trimmed.length() > 255) {
            throw invalid("주소는 255자 이하로 입력해 주세요.");
        }
        return trimmed;
    }

    /** 상세 주소는 선택. 비어 있으면 null로 저장한다. */
    public static String addressDetail(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > 255) {
            throw invalid("상세 주소는 255자 이하로 입력해 주세요.");
        }
        return trimmed;
    }

    private static String required(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw invalid(fieldName + "을(를) 입력해 주세요.");
        }
        return value.trim();
    }

    private static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.INVALID_INPUT, message);
    }
}
