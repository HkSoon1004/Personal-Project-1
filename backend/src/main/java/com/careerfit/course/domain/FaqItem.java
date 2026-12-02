package com.careerfit.course.domain;

/** 자주 묻는 질문 한 개. 동작이 없는 값 객체(record)라 응답에도 그대로 쓴다. */
public record FaqItem(String question, String answer) {
}
