package com.careerfit.global.http;

/** 경로 하나를 처리하는 함수. 컨트롤러의 메서드를 this::signup 처럼 넘긴다. */
@FunctionalInterface
public interface Handler {

    Response handle(Request request);
}
