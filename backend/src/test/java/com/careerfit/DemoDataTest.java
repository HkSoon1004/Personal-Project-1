package com.careerfit;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerfit.SampleData.SampleCohorts;
import com.careerfit.application.domain.ApplicationStatus;
import com.careerfit.application.domain.CohortApplication;
import com.careerfit.application.repository.InMemoryApplicationRepository;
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
    private final InMemoryCohortRepository cohorts = new InMemoryCohortRepository();
    private final InMemoryApplicationRepository applications = new InMemoryApplicationRepository();
    private final InMemoryPaymentRepository payments = new InMemoryPaymentRepository();
    private final InMemoryRefundRepository refunds = new InMemoryRefundRepository();

    private void load(LocalDateTime now) {
        SampleCohorts sampleCohorts = SampleData.load(new InMemoryCourseRepository(), cohorts);
        DemoData.load(sampleCohorts, members, applications, payments, refunds, cohorts, HASHER,
                Clock.fixed(now.atZone(SEOUL).toInstant(), SEOUL));
    }

    @Test
    void 공개_데모_계정은_합격_심사중_불합격_지원서를_하나씩_갖고_합격한_지원서는_결제_기한이_70시간쯤_남는다() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 4, 10, 0);
        load(now);

        Member demo = members.findByLoginId(DemoData.DEMO_LOGIN_ID).orElseThrow();
        assertThat(HASHER.matches(DemoData.DEMO_PASSWORD, demo.getPasswordHash())).isTrue();
        List<CohortApplication> demoApplications = applications.findByMemberId(demo.getId());
        assertThat(demoApplications).extracting(CohortApplication::getStatus)
                .containsExactlyInAnyOrder(ApplicationStatus.ACCEPTED, ApplicationStatus.SUBMITTED,
                        ApplicationStatus.REJECTED);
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

        assertThat(applications.countByStatus(ApplicationStatus.CONFIRMED)).isEqualTo(4);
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
        assertThat(applications.countByStatus(ApplicationStatus.CONFIRMED)).isEqualTo(5);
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
            assertThat(body.isArray() ? body.size() : body.path("applications").size()).isEqualTo(3);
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
