package com.careerfit.refund.service;

import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.global.error.BusinessException;
import com.careerfit.global.error.ErrorCode;
import com.careerfit.member.repository.MemberRepository;
import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.payment.repository.PaymentRepository;
import com.careerfit.refund.dto.AdminPaymentResponse;
import com.careerfit.refund.dto.AdminPaymentsResponse;
import com.careerfit.refund.repository.RefundRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * 관리자 결제·환불 현황 (FR-ADM-05, A-05).
 * 결제 기록(payment)과 환불 기록(refund)을 함께 보여 주므로 refund 패키지에 둔다 (payment는 refund를 모른다).
 */
public class AdminPaymentService {

    /** 승인된 적이 있는 결제만 보여 준다 (준비·실패·만료된 시도는 빼고) */
    private static final Set<PaymentStatus> PAID = Set.of(
            PaymentStatus.DONE, PaymentStatus.PARTIAL_CANCELED, PaymentStatus.CANCELED);

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final ApplicationRepository applicationRepository;
    private final CohortRepository cohortRepository;
    private final CourseRepository courseRepository;
    private final MemberRepository memberRepository;

    public AdminPaymentService(PaymentRepository paymentRepository, RefundRepository refundRepository,
                               ApplicationRepository applicationRepository, CohortRepository cohortRepository,
                               CourseRepository courseRepository, MemberRepository memberRepository) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.applicationRepository = applicationRepository;
        this.cohortRepository = cohortRepository;
        this.courseRepository = courseRepository;
        this.memberRepository = memberRepository;
    }

    /**
     * 결제·환불 목록과 합계. 최근에 결제한 순.
     *
     * @param cohortId null이면 모든 기수. 없는 기수면 404 NOT_FOUND
     */
    public AdminPaymentsResponse getPayments(Long cohortId) {
        if (cohortId != null && cohortRepository.findById(cohortId).isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "기수를 찾을 수 없습니다.");
        }
        return AdminPaymentsResponse.of(findPayments(cohortId));
    }

    /** 결제 한 건 (관리자가 환불을 다시 시도한 뒤 화면에 돌려준다). 없으면 404 NOT_FOUND */
    public AdminPaymentResponse getPayment(long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "결제 정보를 찾을 수 없습니다."));
        return toResponse(payment, applicationRepository.findById(payment.getApplicationId()).orElseThrow());
    }

    /** 최근 결제 limit건 (대시보드) */
    public List<AdminPaymentResponse> getRecentPayments(int limit) {
        return findPayments(null).stream().limit(limit).toList();
    }

    // 지금은 메모리 저장소라 결제마다 지원서·기수·회원을 찾아도 빠르다. DB를 붙이면 JOIN 한 번으로 바꾼다.
    private List<AdminPaymentResponse> findPayments(Long cohortId) {
        return paymentRepository.findByStatusIn(PAID).stream()
                .map(payment -> toResponse(payment, applicationRepository.findById(payment.getApplicationId())
                        .orElseThrow()))
                .filter(response -> cohortId == null || response.cohortId() == cohortId)
                .sorted(Comparator.comparing(AdminPaymentResponse::approvedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private AdminPaymentResponse toResponse(Payment payment, CohortApplication application) {
        Cohort cohort = cohortRepository.findById(application.getCohortId()).orElseThrow();
        String orderName = courseRepository.findById(cohort.getCourseId()).orElseThrow().getTitle()
                + " " + cohort.getGeneration() + "기";
        return AdminPaymentResponse.of(payment, cohort.getId(), orderName,
                memberRepository.findById(application.getMemberId()).orElseThrow(),
                refundRepository.findByPaymentId(payment.getId()).stream().findFirst().orElse(null));
    }
}
