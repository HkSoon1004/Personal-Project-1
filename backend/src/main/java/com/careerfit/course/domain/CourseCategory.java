package com.careerfit.course.domain;

import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;

/** 과정 분야 (course.category). 화면에 보이는 한글 이름은 프론트가 정한다. */
public enum CourseCategory {
    BACKEND,
    FRONTEND,
    DESIGN,
    PM;

    /** 쿼리 파라미터 같은 문자열을 분야로 바꾼다. 없는 값이면 400 INVALID_INPUT. */
    public static CourseCategory from(String value) {
        for (CourseCategory category : values()) {
            if (category.name().equals(value)) {
                return category;
            }
        }
        throw new BusinessException(ErrorCode.INVALID_INPUT, "분야는 BACKEND, FRONTEND, DESIGN, PM 중 하나여야 합니다.");
    }
}
