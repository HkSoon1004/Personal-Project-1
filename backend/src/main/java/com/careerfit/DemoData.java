package com.careerfit;

import com.careerfit.SampleData.SampleCohorts;
import com.careerfit.application.domain.ApplicationAnswers;
import com.careerfit.application.domain.ApplicationChannel;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.coupon.domain.Coupon;
import com.careerfit.coupon.domain.DiscountType;
import com.careerfit.coupon.repository.CouponRepository;
import com.careerfit.global.auth.PasswordHasher;
import com.careerfit.member.domain.Member;
import com.careerfit.member.repository.MemberRepository;
import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.repository.PaymentRepository;
import com.careerfit.refund.domain.Refund;
import com.careerfit.refund.domain.RefundPolicy;
import com.careerfit.refund.domain.RefundQuote;
import com.careerfit.refund.repository.RefundRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 시연용 데이터: 회원, 지원서, 결제, 환불.
 * 이 프로젝트는 DB 없이 메모리 저장소로 운영해서, 서버가 재시작하면(Render 무료 플랜의 잠들기, 재배포) 데이터가 모두 사라진다.
 * 언제 들어와도 화면이 비어 있지 않도록 서버가 뜰 때마다 이 데이터를 넣는다. (DEMO_DATA=false면 넣지 않는다)
 *
 * <ul>
 *   <li><b>공개 데모 계정</b> (DEMO_LOGIN_ID / DEMO_PASSWORD): 방문자가 로그인해서 둘러보는 계정.
 *       합격(결제 가능)·심사중·불합격 지원서를 하나씩 갖고 있어 바로 결제(토스 테스트 모드)와 환불까지 해볼 수 있다.
 *       비밀번호는 로그인 화면에 공개하는 값이라 비밀 값이 아니다.</li>
 *   <li><b>다른 데모 회원 6명</b>: 관리자 화면(심사, 결제·환불 현황, 대시보드)을 채우는 용도.
 *       비밀번호는 서버가 뜰 때마다 무작위로 만들어 아무도 로그인할 수 없다.
 *       결제 키가 가짜라서 이 회원들의 결제는 토스로 환불할 수 없기 때문이다.
 *       (데모 결제 키는 DemoPaymentGateway가 토스를 부르지 않고 환불 성공으로 처리한다)</li>
 *   <li><b>폐강 시연</b>: 모집이 어제 끝났는데 확정 인원(3명)이 최소 인원(8명)보다 적은 PM 5기.
 *       서버가 뜨고 첫 스케줄러 실행(5초 뒤)에서 폐강 배치가 폐강하고 3명을 전액 환불한다. 공개 데모 계정도 이 3명에 들어 있다.</li>
 *   <li><b>쿠폰</b> (FR-EXT-03): 결제 화면에서 바로 써 볼 수 있는 WELCOME10(10% 할인, 로그인 화면에 안내)과
 *       정액 쿠폰, 관리자 화면에서 상태를 보여 줄 기간 지난 쿠폰·사용 중지한 쿠폰.</li>
 *   <li><b>환불 재시도 시연</b>: 자동 재시도 3번이 모두 실패한 환불 한 건. 관리자 결제·환불 현황에 "처리 필요"로 보이고,
 *       "다시 시도"를 누르면 데모 결제라 성공한다.</li>
 * </ul>
 *
 * 시각은 모두 "서버가 뜬 시각" 기준의 상대값이다 (예: 3일 전에 지원). 기수의 남은 자리(reservedCount)는
 * SampleData의 값을 그대로 두고, 여기서 넣는 수강 확정자는 그 자리 중 일부로 본다.
 * 상태는 도메인 메서드(accept, confirm, refund 등)로만 바꿔서 실제 흐름과 같은 규칙을 지킨다.
 */
final class DemoData {

    /** 공개 데모 계정. 로그인 화면(LoginPage)과 docs/deploy.md에 같은 값을 적어 둔다. */
    static final String DEMO_LOGIN_ID = "demo";
    static final String DEMO_PASSWORD = "demo1234!";
    /** 결제 화면에서 써 볼 수 있는 쿠폰 코드. 로그인 화면(LoginPage)에 함께 안내한다. */
    static final String DEMO_COUPON_CODE = "WELCOME10";

    /** 데모 결제의 결제 키 앞부분. 토스가 만든 실제 결제 키는 이렇게 시작하지 않는다 */
    private static final String DEMO_PAYMENT_KEY_PREFIX = "demo_";

    /** 시연용 데이터가 만든 가짜 결제인지 (DemoPaymentGateway가 토스를 부르지 않고 환불 성공으로 처리한다) */
    static boolean isDemoPaymentKey(String paymentKey) {
        return paymentKey != null && paymentKey.startsWith(DEMO_PAYMENT_KEY_PREFIX);
    }

    private final MemberRepository memberRepository;
    private final ApplicationRepository applicationRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final CohortRepository cohortRepository;
    private final CouponRepository couponRepository;
    private final PasswordHasher passwordHasher;
    private final LocalDateTime now;

    private DemoData(MemberRepository memberRepository, ApplicationRepository applicationRepository,
                     PaymentRepository paymentRepository, RefundRepository refundRepository,
                     CohortRepository cohortRepository, CouponRepository couponRepository,
                     PasswordHasher passwordHasher, Clock clock) {
        this.memberRepository = memberRepository;
        this.applicationRepository = applicationRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.cohortRepository = cohortRepository;
        this.couponRepository = couponRepository;
        this.passwordHasher = passwordHasher;
        this.now = LocalDateTime.now(clock);
    }

    static void load(SampleCohorts cohorts, MemberRepository memberRepository,
                     ApplicationRepository applicationRepository, PaymentRepository paymentRepository,
                     RefundRepository refundRepository, CohortRepository cohortRepository,
                     CouponRepository couponRepository, PasswordHasher passwordHasher, Clock clock) {
        new DemoData(memberRepository, applicationRepository, paymentRepository, refundRepository,
                cohortRepository, couponRepository, passwordHasher, clock).load(cohorts);
    }

    private void load(SampleCohorts c) {
        coupons();

        // 공개 데모 계정: 백엔드 12기 합격(결제 기한 약 70시간 남음), 프론트엔드 9기 심사중, Next.js 8기 불합격
        long demo = member(DEMO_LOGIN_ID, passwordHasher.hash(DEMO_PASSWORD), "체험회원", "01000000000");
        accepted(demo, c.backend12(), 3, 0);
        submitted(demo, c.frontend9(), 1);
        rejected(demo, c.next8(), 25, 20);

        // 다른 데모 회원: 로그인할 수 없는 비밀번호
        long minjun = member("student01", randomPasswordHash(), "김민준", "01012340001");
        long seoyeon = member("student02", randomPasswordHash(), "이서연", "01012340002");
        long jiho = member("student03", randomPasswordHash(), "박지호", "01012340003");
        long yujin = member("student04", randomPasswordHash(), "최유진", "01012340004");
        long haeun = member("student05", randomPasswordHash(), "정하은", "01012340005");
        long doyoon = member("student06", randomPasswordHash(), "강도윤", "01012340006");

        // 백엔드 12기: 수강 확정 2, 심사중 1, 전액 환불 1, 결제 기한 만료 1
        confirmed(minjun, c.backend12(), 9);
        confirmed(seoyeon, c.backend12(), 7);
        submitted(jiho, c.backend12(), 2);
        refunded(yujin, c.backend12(), 8, 2, "개인 일정 변경");
        expired(haeun, c.backend12(), 10);
        // 프론트엔드 9기: 심사중 1, 합격(결제 대기) 1, 본인 취소 1
        submitted(seoyeon, c.frontend9(), 3);
        accepted(doyoon, c.frontend9(), 4, 1);
        canceled(minjun, c.frontend9(), 6, 5);
        // 디자인 7기: 수강 확정 1 (환불을 요청했지만 자동 재시도 3번이 모두 실패), 심사중 1
        refundFailedThreeTimes(jiho, c.design7(), 5, 1);
        submitted(haeun, c.design7(), 1);
        // PM 6기: 심사중 1, 불합격 1
        submitted(yujin, c.pm6(), 2);
        rejected(doyoon, c.pm6(), 6, 4);
        // Next.js 8기 (개강함): 수강 확정 1, 개강 후 부분 환불 1
        confirmed(doyoon, c.next8(), 30);
        refunded(haeun, c.next8(), 28, 1, "수강 시간 확보 어려움");

        // PM 5기: 모집이 어제 끝났는데 확정 3명 < 최소 8명 → 서버가 뜬 직후 폐강 배치가 폐강하고 전액 환불한다
        long pm5 = underfilledCohort(c.pmCourse());
        confirmed(demo, pm5, 12);
        confirmed(minjun, pm5, 14);
        confirmed(jiho, pm5, 13);
    }

    /** 모집이 어제 끝났고 일주일 뒤 개강하는 PM 5기 (정원 25명, 최소 8명). 찬 자리 3개는 아래 수강 확정 3명이다. */
    private long underfilledCohort(long pmCourseId) {
        LocalDateTime recruitEnd = daysAgo(1);
        Cohort cohort = Cohort.register(pmCourseId, 5, daysAgo(30), recruitEnd,
                        now.toLocalDate().plusDays(7), now.toLocalDate().plusDays(7).plusMonths(6),
                        25, 8, 3_400_000)
                .withSampleState(CohortStatus.CLOSED, 3);
        return cohortRepository.save(cohort).getId();
    }

    /** 쿠폰: 모집 기간 동안 쓸 수 있는 두 장 + 관리자 화면 상태 시연용 두 장 */
    private void coupons() {
        LocalDateTime start = now.minusDays(1).withNano(0);
        LocalDateTime end = now.plusDays(90).withNano(0);
        couponRepository.save(Coupon.create(DEMO_COUPON_CODE, "신규 회원 10% 할인", DiscountType.RATE, 10,
                start, end, 100, now));
        couponRepository.save(Coupon.create("CAREER300K", "수강 확정 응원 30만원 할인", DiscountType.FIXED, 300_000,
                start, end, 20, now));
        couponRepository.save(Coupon.create("AUTUMN2026", "가을 특별 5% 할인", DiscountType.RATE, 5,
                now.minusDays(60).withNano(0), now.minusDays(30).withNano(0), 50, now));
        Coupon stopped = couponRepository.save(Coupon.create("TEST5000", "내부 테스트 5천원 할인", DiscountType.FIXED,
                5_000, start, end, 10, now));
        couponRepository.update(stopped.deactivate());
    }

    private long member(String loginId, String passwordHash, String name, String phone) {
        Member member = Member.signUp(loginId, loginId + "@example.com", passwordHash, name, phone,
                "04524", "서울특별시 중구 세종대로 110", null, daysAgo(40));
        return memberRepository.save(member).getId();
    }

    private String randomPasswordHash() {
        return passwordHasher.hash(UUID.randomUUID().toString());
    }

    private void submitted(long memberId, long cohortId, int submittedDaysAgo) {
        applicationRepository.save(submit(memberId, cohortId, submittedDaysAgo));
    }

    private void canceled(long memberId, long cohortId, int submittedDaysAgo, int canceledDaysAgo) {
        applicationRepository.save(submit(memberId, cohortId, submittedDaysAgo).cancel(daysAgo(canceledDaysAgo)));
    }

    private void rejected(long memberId, long cohortId, int submittedDaysAgo, int reviewedDaysAgo) {
        applicationRepository.save(submit(memberId, cohortId, submittedDaysAgo).reject(daysAgo(reviewedDaysAgo)));
    }

    /**
     * 합격 (결제 대기). 합격 시각은 acceptedDaysAgo일 전에서 2시간 더 전이고, 결제 기한은 그로부터 72시간 뒤다.
     * 예: acceptedDaysAgo = 0이면 결제 기한이 약 70시간 남는다.
     */
    private void accepted(long memberId, long cohortId, int submittedDaysAgo, int acceptedDaysAgo) {
        applicationRepository.save(submit(memberId, cohortId, submittedDaysAgo)
                .accept(daysAgo(acceptedDaysAgo).minusHours(2)));
    }

    /** 합격 후 결제 기한(72시간)까지 결제하지 않아 만료됨 */
    private void expired(long memberId, long cohortId, int submittedDaysAgo) {
        LocalDateTime acceptedAt = daysAgo(submittedDaysAgo - 1);
        applicationRepository.save(submit(memberId, cohortId, submittedDaysAgo)
                .accept(acceptedAt)
                .expire(acceptedAt.plus(CohortApplication.PAYMENT_PERIOD)));
    }

    /** 합격 다음 날 결제해서 수강 확정 */
    private CohortApplication confirmed(long memberId, long cohortId, int submittedDaysAgo) {
        LocalDateTime acceptedAt = daysAgo(submittedDaysAgo - 1);
        LocalDateTime paidAt = acceptedAt.plusDays(1);
        CohortApplication application = applicationRepository.save(submit(memberId, cohortId, submittedDaysAgo)
                .accept(acceptedAt)
                .confirm(paidAt));
        Payment payment = Payment.ready(application.getId(), "CF-DEMO-" + UUID.randomUUID(),
                cohort(cohortId).getPrice(), paidAt)
                .approve(DEMO_PAYMENT_KEY_PREFIX + UUID.randomUUID(), "카드", paidAt, paidAt);
        paymentRepository.save(payment);
        return application;
    }

    /**
     * 수강 확정 후 환불. 환불액은 실제 환불과 같은 RefundPolicy로 계산한다 (개강 전이면 전액, 개강 후면 진행 정도에 따라 일부).
     * 서버가 늦게 재시작해서 정책상 환불할 수 없는 시점이 되면 수강 확정 상태로 둔다.
     */
    private void refunded(long memberId, long cohortId, int submittedDaysAgo, int refundedDaysAgo, String reason) {
        CohortApplication application = confirmed(memberId, cohortId, submittedDaysAgo);
        Payment payment = paymentRepository.findByApplicationId(application.getId()).getFirst();
        Cohort cohort = cohort(cohortId);
        LocalDateTime refundedAt = daysAgo(refundedDaysAgo);
        RefundQuote quote = new RefundPolicy().calculate(payment.getAmount(), cohort.getStartDate(),
                cohort.getEndDate(), false, refundedAt.toLocalDate());
        if (!quote.isRefundable()) {
            return;
        }
        boolean fullRefund = quote.amount() == payment.getAmount();
        paymentRepository.update(fullRefund
                ? payment.cancel(reason, refundedAt)
                : payment.partialCancel(reason, refundedAt));
        refundRepository.save(Refund.request(payment.getId(), quote.amount(), reason, refundedAt)
                .complete(refundedAt));
        applicationRepository.update(application.refund(refundedAt));
    }

    /**
     * 수강 확정 후 환불을 요청했지만 토스 취소가 처음 요청과 자동 재시도 3번(5분 간격) 모두 실패한 상태.
     * 결제는 결제 완료, 지원서는 수강 확정 그대로이고, 관리자 화면에 "처리 필요"로 보인다.
     */
    private void refundFailedThreeTimes(long memberId, long cohortId, int submittedDaysAgo, int requestedDaysAgo) {
        CohortApplication application = confirmed(memberId, cohortId, submittedDaysAgo);
        Payment payment = paymentRepository.findByApplicationId(application.getId()).getFirst();
        LocalDateTime requestedAt = daysAgo(requestedDaysAgo);
        Refund refund = Refund.request(payment.getId(), payment.getAmount(), "개인 사정", requestedAt).fail(requestedAt);
        for (int i = 1; i <= Refund.MAX_AUTO_RETRIES; i++) {
            LocalDateTime retriedAt = requestedAt.plus(Refund.RETRY_INTERVAL.multipliedBy(i));
            refund = refund.retry(retriedAt).fail(retriedAt);
        }
        refundRepository.save(refund);
    }

    private CohortApplication submit(long memberId, long cohortId, int submittedDaysAgo) {
        ApplicationAnswers answers = new ApplicationAnswers(
                "실무에서 바로 쓸 수 있는 역량을 체계적으로 익히고 싶어 지원합니다.",
                "독학으로 작은 개인 프로젝트를 두 개 만들어 보았습니다.",
                ApplicationChannel.values()[(int) (memberId % ApplicationChannel.values().length)]);
        return CohortApplication.submit(memberId, cohortId, answers, daysAgo(submittedDaysAgo));
    }

    private Cohort cohort(long cohortId) {
        return cohortRepository.findById(cohortId).orElseThrow();
    }

    private LocalDateTime daysAgo(int days) {
        return now.minusDays(days);
    }
}
