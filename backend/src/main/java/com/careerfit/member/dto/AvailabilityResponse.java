package com.careerfit.member.dto;

/** 중복확인 응답: { "available": true } 면 사용할 수 있다. */
public record AvailabilityResponse(boolean available) {
}
