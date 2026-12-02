package com.careerfit.application.dto;

import com.careerfit.application.domain.ApplicationAnswers;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.member.domain.Member;
import java.time.LocalDateTime;

/**
 * 관리자 심사 화면(A-04)의 지원서 한 건. 회원용 응답과 달리 지원자 연락처가 들어간다.
 *
 * @param paymentDueAt 결제 기한. 합격 전에는 null
 */
public record AdminApplicationResponse(
        long id,
        String status,
        LocalDateTime appliedAt,
        LocalDateTime reviewedAt,
        LocalDateTime paymentDueAt,
        ApplicationAnswers answers,
        Applicant applicant
) {

    /** 지원자 정보. 심사에 필요한 연락처만 담고 주소는 넣지 않는다. */
    public record Applicant(long id, String name, String email, String phone) {
    }

    public static AdminApplicationResponse of(CohortApplication application, Member member) {
        return new AdminApplicationResponse(
                application.getId(),
                application.getStatus().name(),
                application.getCreatedAt(),
                application.getReviewedAt(),
                application.getPaymentDueAt(),
                application.getAnswers(),
                new Applicant(member.getId(), member.getName(), member.getEmail(), member.getPhone())
        );
    }
}
