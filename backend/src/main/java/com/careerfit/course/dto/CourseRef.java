package com.careerfit.course.dto;

import com.careerfit.course.domain.Course;

/** 다른 응답 안에 붙이는 과정의 짧은 정보 (기수·지원서가 어느 과정 것인지 보여 줄 때) */
public record CourseRef(long id, String title, String category) {

    public static CourseRef from(Course course) {
        return new CourseRef(course.getId(), course.getTitle(), course.getCategory().name());
    }
}
