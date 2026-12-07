package com.careerfit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.SampleData.SampleCohorts;
import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.InMemoryApplicationRepository;
import com.careerfit.application.service.ApplicationNotifier;
import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.service.CohortCancellationService;
import com.careerfit.coupon.repository.InMemoryCouponRepository;
import com.careerfit.coupon.service.CouponService;
import com.careerfit.global.lock.KeyedLocks;
import com.careerfit.global.mail.LoggingMailer;
import com.careerfit.payment.gateway.PaymentGateway;
import com.careerfit.payment.gateway.PaymentGatewayException;
import com.careerfit.payment.gateway.PgApproval;
import com.careerfit.payment.service.PaymentNotifier;
import com.careerfit.refund.domain.RefundPolicy;
import com.careerfit.refund.service.RefundService;
import com.careerfit.cohort.repository.InMemoryCohortRepository;
import com.careerfit.course.repository.InMemoryCourseRepository;
import com.careerfit.global.auth.BcryptPasswordHasher;
import com.careerfit.global.config.AdminAccount;
import com.careerfit.global.config.AppConfig;
import com.careerfit.global.http.ApiServer;
import com.careerfit.member.domain.Member;
import com.careerfit.member.repository.InMemoryMemberRepository;
import com.careerfit.payment.domain.Payment;
import com.careerfit.payment.domain.PaymentStatus;
import com.careerfit.payment.repository.InMemoryPaymentRepository;
import com.careerfit.refund.domain.Refund;
import com.careerfit.refund.domain.RefundStatus;
import com.careerfit.refund.repository.InMemoryRefundRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 시연용 데이터(DemoData)가 실제 흐름과 같은 규칙을 지키는지, 공개 데모 계정으로 로그인할 수 있는지 확인한다. */
class DemoDataTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final BcryptPasswordHasher HASHER = new BcryptPasswordHasher(4);

    private final InMemoryMemberRepository members = new InMemoryMemberRepository();
    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryCohortRepository cohorts = new InMemoryCohortRepository();
    private final InMemoryApplicationRepository applications = new InMemoryApplicationRepository();
    private final InMemoryPaymentRepository payments = new InMemoryPaymentRepository();
    private final InMemoryRefundRepository refunds = new InMemoryRefundRepository();
    private final InMemoryCouponRepository coupons = new InMemoryCouponRepository();

    private void load(LocalDateTime now) {
        SampleCohorts sampleCohorts = SampleData.load(courses, cohorts);
        DemoData.load(sampleCohorts, members, applications, payments, refunds, cohorts, coupons, HASHER,
                Clock.fixed(now.atZone(SEOUL).toInstant(), SEOUL));
    }

    @Test
    void 공개_데모_계정은_합격_심사중_불합격_수강확정_지원서를_갖고_합격한_지원서는_결제_기한이_70시간쯤_남는다() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 4, 10, 0);
        load(now);

        Member demo = members.findByLoginId(DemoData.DEMO_LOGIN_ID).orElseThrow();
        assertThat(HASHER.matches(DemoData.DEMO_PASSWORD, demo.getPasswordHash())).isTrue();
        List<CohortApplication> demoApplications = applications.findByMemberId(demo.getId());
        assertThat(demoApplications).extracting(CohortApplication::getStatus)
                .containsExactlyInAnyOrder(ApplicationStatus.ACCEPTED, ApplicationStatus.SUBMITTED,
                        ApplicationStatus.REJECTED, ApplicationStatus.CONFIRMED); // 수강 확정은 곧 폐강될 PM 5기
        CohortApplication accepted = demoApplications.stream()
                .filter(a -> a.getStatus() == ApplicationStatus.ACCEPTED).findFirst().orElseThrow();
        assertThat(accepted.getPaymentDueAt()).isEqualTo(now.plusHours(70));
    }

    @Test
    void 다른_데모_회원은_공개_비밀번호로_로그인할_수_없다() {
        load(LocalDateTime.of(2026, 12, 4, 10, 0));

        Member other = members.findByLoginId("student01").orElseThrow();
        assertThat(HASHER.matches(DemoData.DEMO_PASSWORD, other.getPasswordHash())).isFalse();
    }

    @Test
    void 수강_확정과_환불_지원서는_기수_가격과_같은_결제를_갖고_환불은_완료_상태다() {
        load(LocalDateTime.of(2026, 12, 4, 10, 0));

        assertThat(applications.countByStatus(ApplicationStatus.CONFIRMED)).isEqualTo(7);
        assertThat(applications.countByStatus(ApplicationStatus.REFUNDED)).isEqualTo(2);
        for (long memberId = 1; memberId <= 7; memberId++) {
            for (CohortApplication application : applications.findByMemberId(memberId)) {
                List<Payment> found = payments.findByApplicationId(application.getId());
                switch (application.getStatus()) {
                    case CONFIRMED -> {
                        assertThat(found).singleElement().satisfies(p -> {
                            assertThat(p.getStatus()).isEqualTo(PaymentStatus.DONE);
                            assertThat(p.getAmount()).isEqualTo(
                                    cohorts.findById(application.getCohortId()).orElseThrow().getPrice());
                        });
                    }
                    case REFUNDED -> {
                        Payment payment = found.getFirst();
                        assertThat(payment.getStatus()).isIn(PaymentStatus.CANCELED, PaymentStatus.PARTIAL_CANCELED);
                        assertThat(refunds.findByPaymentId(payment.getId())).singleElement()
                                .extracting(Refund::getStatus).isEqualTo(RefundStatus.DONE);
                    }
                    default -> assertThat(found).isEmpty();
                }
            }
        }
    }

    private RefundService refundService(PaymentGateway gateway) {
        return new RefundService(payments, refunds, applications, cohorts, courses, members, gateway,
                new PaymentNotifier(new LoggingMailer()), new RefundPolicy(),
                new CouponService(coupons, Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL)), new KeyedLocks(),
                Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));
    }

    /** 토스에 보내면 항상 실패하는 PG. 데모 결제가 토스까지 가지 않는지 확인한다. */
    private static final PaymentGateway ALWAYS_FAILING = new PaymentGateway() {
        @Override
        public PgApproval confirm(String paymentKey, String orderId, long amount) {
            throw new PaymentGatewayException("NOT_FOUND_PAYMENT", "존재하지 않는 결제입니다.", false);
        }

        @Override
        public void cancel(String paymentKey, String reason, Long cancelAmount, String idempotencyKey) {
            throw new PaymentGatewayException("NOT_FOUND_PAYMENT", "존재하지 않는 결제입니다.", false);
        }
    };

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 10, 0);

    @Test
    void 서버가_뜬_뒤_폐강_배치가_PM_5기를_폐강하고_데모_결제는_토스를_부르지_않고_전액_환불한다() {
        load(NOW);
        RefundService refundService = refundService(new DemoPaymentGateway(ALWAYS_FAILING));
        CohortCancellationService batch = new CohortCancellationService(cohorts, courses, applications, payments,
                members, refundService, new ApplicationNotifier(new LoggingMailer()),
                Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));

        assertThat(batch.cancelUnderfilledCohorts()).isEqualTo(1);

        Cohort pm5 = cohorts.search(null, CohortStatus.CANCELED).getFirst();
        assertThat(pm5.getGeneration()).isEqualTo(5);
        assertThat(pm5.getReservedCount()).isZero();
        assertThat(applications.findByCohortId(pm5.getId())).hasSize(3)
                .allSatisfy(a -> assertThat(a.getStatus()).isEqualTo(ApplicationStatus.REFUNDED));
        assertThat(refunds.findByStatus(RefundStatus.FAILED)).hasSize(1); // 원래 있던 "처리 필요" 한 건만
    }

    @Test
    void 자동_재시도를_모두_실패한_환불이_한_건_있고_관리자가_다시_시도하면_데모_결제라_성공한다() {
        load(NOW);
        Refund failed = refunds.findByStatus(RefundStatus.FAILED).getFirst();
        assertThat(failed.needsManualAction()).isTrue();

        refundService(new DemoPaymentGateway(ALWAYS_FAILING)).retryByAdmin(failed.getId());

        assertThat(refunds.findById(failed.getId()).orElseThrow().getStatus()).isEqualTo(RefundStatus.DONE);
    }

    @Test
    void 데모가_아닌_결제는_실제_PG로_넘긴다() {
        assertThatThrownBy(() -> new DemoPaymentGateway(ALWAYS_FAILING).cancel("tgen_real", "환불", null, "k"))
                .isInstanceOf(PaymentGatewayException.class);
    }

    @Test
    void 개강_전_환불은_전액이고_개강_후_환불은_일부만_돌려준다() {
        load(LocalDateTime.of(2026, 12, 4, 10, 0));

        assertThat(payments.findByStatusIn(List.of(PaymentStatus.CANCELED))).hasSize(1);
        assertThat(payments.findByStatusIn(List.of(PaymentStatus.PARTIAL_CANCELED))).hasSize(1);
    }

    @Test
    void 서버가_한참_뒤에_떠서_환불할_수_없는_시점이면_그_지원서는_수강_확정으로_남는다() {
        load(LocalDateTime.of(2027, 4, 1, 10, 0));

        // Next.js 8기(2026-12-01 개강)는 환불 요청일(3월 31일)에 절반 넘게 지나 환불 대상이 아니다.
        // 백엔드 12기(2027-01-04 개강)는 아직 절반이 안 지나 일부 환불된다.
        assertThat(applications.countByStatus(ApplicationStatus.REFUNDED)).isEqualTo(1);
        assertThat(applications.countByStatus(ApplicationStatus.CONFIRMED)).isEqualTo(8);
    }

    @Test
    void 서버를_데모_데이터와_함께_띄우면_공개_데모_계정으로_로그인해서_내_지원_현황을_볼_수_있다() throws Exception {
        ApiServer server = Application.start(new AppConfig(0, false, null, null, true), Clock.system(SEOUL), HASHER);
        try {
            HttpClient client = HttpClient.newHttpClient();
            String base = "http://localhost:" + server.port();
            HttpResponse<String> login = client.send(HttpRequest.newBuilder(URI.create(base + "/api/auth/login"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"loginId\":\"demo\",\"password\":\"demo1234!\"}"))
                    .build(), HttpResponse.BodyHandlers.ofString());
            assertThat(login.statusCode()).isEqualTo(200);
            String cookie = login.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];

            HttpResponse<String> mine = client.send(HttpRequest.newBuilder(URI.create(base + "/api/me/applications"))
                    .header("Cookie", cookie).GET().build(), HttpResponse.BodyHandlers.ofString());

            assertThat(mine.statusCode()).isEqualTo(200);
            JsonNode body = new ObjectMapper().readTree(mine.body());
            assertThat(body.isArray() ? body.size() : body.path("applications").size()).isEqualTo(4);
        } finally {
            server.stop();
        }
    }

    @Test
    void 데모_데이터가_있어도_관리자_대시보드와_결제_현황이_정상으로_응답한다() throws Exception {
        ApiServer server = Application.start(new AppConfig(0, false, new AdminAccount("admin", "admin1234"), null, true),
                Clock.system(SEOUL), HASHER);
        try {
            HttpClient client = HttpClient.newHttpClient();
            String base = "http://localhost:" + server.port();
            HttpResponse<String> login = client.send(HttpRequest.newBuilder(URI.create(base + "/api/auth/login"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"loginId\":\"admin\",\"password\":\"admin1234\"}"))
                    .build(), HttpResponse.BodyHandlers.ofString());
            String cookie = login.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];

            for (String path : List.of("/api/admin/dashboard", "/api/admin/payments", "/api/admin/cohorts/1/applications")) {
                HttpResponse<String> response = client.send(HttpRequest.newBuilder(URI.create(base + path))
                        .header("Cookie", cookie).GET().build(), HttpResponse.BodyHandlers.ofString());
                assertThat(response.statusCode()).as(path).isEqualTo(200);
            }
        } finally {
            server.stop();
        }
    }
}
