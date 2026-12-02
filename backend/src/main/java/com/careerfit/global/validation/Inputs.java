package com.careerfit.global.validation;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * 요청 DTO 생성자에서 쓰는 입력값 검사 도우미. 규칙에 맞지 않으면 400 INVALID_INPUT을 던진다.
 * message에는 어느 항목이 틀렸는지 적어 화면에 그대로 보여 줄 수 있게 한다.
 */
public final class Inputs {

    private Inputs() {
    }

    /** 필수 글자: 앞뒤 공백을 지우고, 비어 있거나 maxLength를 넘으면 오류 */
    public static String text(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw invalid(fieldName + "을(를) 입력해 주세요.");
        }
        String trimmed = value.strip();
        if (trimmed.length() > maxLength) {
            throw invalid(fieldName + "은(는) " + maxLength + "자 이하로 입력해 주세요.");
        }
        return trimmed;
    }

    /** 필수 값 (숫자·날짜·선택지 등) */
    public static <T> T required(T value, String fieldName) {
        if (value == null) {
            throw invalid(fieldName + "을(를) 입력해 주세요.");
        }
        return value;
    }

    /**
     * 목록: null이면 빈 목록, maxSize를 넘으면 오류. 각 항목은 normalizer로 검사·정리한다.
     * 돌려주는 목록은 바꿀 수 없다.
     */
    public static <T> List<T> list(List<T> values, String fieldName, int maxSize, UnaryOperator<T> normalizer) {
        if (values == null) {
            return List.of();
        }
        if (values.size() > maxSize) {
            throw invalid(fieldName + "은(는) " + maxSize + "개까지 넣을 수 있습니다.");
        }
        return values.stream()
                .map(item -> normalizer.apply(required(item, fieldName + " 항목")))
                .toList();
    }

    public static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.INVALID_INPUT, message);
    }
}
