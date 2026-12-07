package com.careerfit.payment;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerfit.Application;
import com.careerfit.global.auth.BcryptPasswordHasher;
import com.careerfit.global.config.AdminAccount;
import com.careerfit.global.config.AppConfig;
import com.careerfit.global.http.ApiServer;
import com.careerfit.global.json.ObjectMappers;
import com.careerfit.support.FakePaymentGateway;
import com.careerfit.support.MutableClock;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 결제 API 테스트. 가짜 PG를 넣어 서버를 띄우고, 지원 → 합격 → 결제 준비 → 승인을 HTTP로 진행한다.
 * 세부 규칙(만료, 실패, 보상 처리)은 PaymentServiceTest에서 확인하고, 여기서는 경로·권한·응답 형식을 본다.
 */
class PaymentApiTest {

    private static final ObjectMapper JSON = ObjectMappers.create();
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0);

    private ApiServer server;
    private final HttpClient client = HttpClient.newHttpClient();
    private final FakePaymentGateway gateway = new FakePaymentGateway();
    private String userCookie;
    private String adminCookie;
    private long cohortId;
    private long applicationId;

    @BeforeEach
    void startServer() throws Exception {
        server = Application.start(new AppConfig(0, false, new AdminAccount("admin", "admin1234")),
                new MutableClock(NOW, ZoneId.of("Asia/Seoul")), new BcryptPasswordHasher(4), gateway);
        adminCookie = login("admin", "admin1234");

        JsonNode cohorts = JSON.readTree(send("GET", "/api/courses/1", null, null).body()).get("cohorts");
        for (JsonNode cohort : cohorts) {
            if (cohort.get("generation").asInt() == 12) {
                cohortId = cohort.get("id").asLong();
            }
        }

        userCookie = signUpAndLogin("user01");
        HttpResponse<String> applied = send("POST", "/api/cohorts/" + cohortId + "/applications",
                Map.of("motivation", "백엔드 개발자가 되고 싶습니다."), userCookie);
        applicationId = JSON.readTree(applied.body()).get("id").asLong();
        send("PATCH", "/api/admin/applications/" + applicationId + "/review", Map.of("result", "ACCEPTED"),
                adminCookie);
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    @Test
    void 결제를_준비하고_승인하면_수강이_확정된다() throws Exception {
        int remainingBefore = remainingSeats();

        HttpResponse<String> prepared = send("POST", "/api/applications/" + applicationId + "/payments", null,
                userCookie);
        assertThat(prepared.statusCode()).as(prepared.body()).isEqualTo(201);
        JsonNode ready = JSON.readTree(prepared.body());
        assertThat(ready.get("orderId").asText()).startsWith("CF-");
        assertThat(ready.get("orderName").asText()).endsWith("12기");
        assertThat(ready.get("amount").asLong()).isPositive();
        assertThat(ready.get("reservedUntil").asText()).isEqualTo("2026-12-03T10:10:00");
        assertThat(remainingSeats()).isEqualTo(remainingBefore - 1);

        HttpResponse<String> confirmed = send("POST", "/api/payments/confirm", Map.of(
                "paymentKey", "pay-key",
                "orderId", ready.get("orderId").asText(),
                "amount", ready.get("amount").asLong()), userCookie);
        assertThat(confirmed.statusCode()).as(confirmed.body()).isEqualTo(200);
        JsonNode result = JSON.readTree(confirmed.body());
        assertThat(result.get("status").asText()).isEqualTo("DONE");
        assertThat(result.get("applicationStatus").asText()).isEqualTo("CONFIRMED");
        assertThat(result.get("approvedAt").asText()).isEqualTo("2026-12-03T10:00:05");

        JsonNode mine = JSON.readTree(send("GET", "/api/me/applications", null, userCookie).body()).get(0);
        assertThat(mine.get("status").asText()).isEqualTo("CONFIRMED");
        assertThat(remainingSeats()).isEqualTo(remainingBefore - 1);
    }

    @Test
    void 관리자가_만든_쿠폰을_결제에_쓰면_얼리버드_가격에서_할인되고_사용_수가_늘어난다() throws Exception {
        assertError(send("GET", "/api/admin/coupons", null, userCookie), 403, "FORBIDDEN");
        HttpResponse<String> created = send("POST", "/api/admin/coupons", Map.of(
                "code", "welcome10", "name", "신규 회원 10% 할인", "discountType", "RATE", "discountValue", 10,
                "validFrom", "2026-12-01T00:00:00", "validUntil", "2026-12-31T23:59:59", "totalQuantity", 100),
                adminCookie);
        assertThat(created.statusCode()).as(created.body()).isEqualTo(201);
        assertThat(JSON.readTree(created.body()).get("code").asText()).isEqualTo("WELCOME10");
        assertError(send("POST", "/api/admin/coupons", Map.of(
                "code", "WELCOME10", "name", "중복", "discountType", "FIXED", "discountValue", 1000,
                "validFrom", "2026-12-01T00:00:00", "validUntil", "2026-12-31T23:59:59", "totalQuantity", 1),
                adminCookie), 409, "DUPLICATE_COUPON_CODE");

        // 백엔드 12기: 정가 4,200,000원, 얼리버드 3,780,000원 (2026-12-13까지) → 10% 쿠폰 378,000원 할인
        HttpResponse<String> quoted = send("GET", "/api/applications/" + applicationId
                + "/payment-quote?couponCode=welcome10", null, userCookie);
        assertThat(quoted.statusCode()).as(quoted.body()).isEqualTo(200);
        JsonNode quote = JSON.readTree(quoted.body());
        assertThat(quote.get("regularPrice").asLong()).isEqualTo(4_200_000);
        assertThat(quote.get("earlyBirdDiscount").asLong()).isEqualTo(420_000);
        assertThat(quote.get("couponDiscount").asLong()).isEqualTo(378_000);
        assertThat(quote.get("amount").asLong()).isEqualTo(3_402_000);
        assertError(send("GET", "/api/applications/" + applicationId + "/payment-quote?couponCode=NOPE",
                null, userCookie), 400, "COUPON_NOT_AVAILABLE");

        JsonNode ready = JSON.readTree(send("POST", "/api/applications/" + applicationId + "/payments",
                Map.of("couponCode", "WELCOME10"), userCookie).body());
        assertThat(ready.get("amount").asLong()).isEqualTo(3_402_000);
        HttpResponse<String> confirmed = send("POST", "/api/payments/confirm", Map.of("paymentKey", "pay-key",
                "orderId", ready.get("orderId").asText(), "amount", 3_402_000), userCookie);
        assertThat(confirmed.statusCode()).as(confirmed.body()).isEqualTo(200);

        JsonNode coupon = JSON.readTree(send("GET", "/api/admin/coupons", null, adminCookie).body()).get(0);
        assertThat(coupon.get("usedCount").asInt()).isEqualTo(1);
        assertThat(coupon.get("status").asText()).isEqualTo("ACTIVE");

        HttpResponse<String> stopped = send("PATCH", "/api/admin/coupons/" + coupon.get("id").asLong()
                + "/deactivate", null, adminCookie);
        assertThat(JSON.readTree(stopped.body()).get("status").asText()).isEqualTo("STOPPED");
    }

    @Test
    void 결제한_뒤_내역을_보고_환불하면_환불_완료가_된다() throws Exception {
        JsonNode ready = JSON.readTree(send("POST", "/api/applications/" + applicationId + "/payments", null,
                userCookie).body());
        long amount = ready.get("amount").asLong();
        send("POST", "/api/payments/confirm", Map.of("paymentKey", "pay-key",
                "orderId", ready.get("orderId").asText(), "amount", amount), userCookie);
        int remainingAfterPayment = remainingSeats();

        // 내역: 12기는 2027-01-04 개강이라 지금(2026-12-03)은 개강 전 → 전액 환불 가능
        JsonNode history = JSON.readTree(send("GET", "/api/me/payments", null, userCookie).body());
        assertThat(history).hasSize(1);
        long paymentId = history.at("/0/paymentId").asLong();
        assertThat(history.at("/0/status").asText()).isEqualTo("DONE");
        assertThat(history.at("/0/refundableAmount").asLong()).isEqualTo(amount);
        assertThat(history.at("/0/refundRule").asText()).isEqualTo("개강 전 · 결제액 전액 환불");

        HttpResponse<String> refunded = send("POST", "/api/payments/" + paymentId + "/refunds",
                Map.of("reason", "개인 사정"), userCookie);
        assertThat(refunded.statusCode()).as(refunded.body()).isEqualTo(200);
        JsonNode result = JSON.readTree(refunded.body());
        assertThat(result.get("status").asText()).isEqualTo("CANCELED");
        assertThat(result.at("/refund/amount").asLong()).isEqualTo(amount);
        assertThat(result.at("/refund/reason").asText()).isEqualTo("개인 사정");

        JsonNode mine = JSON.readTree(send("GET", "/api/me/applications", null, userCookie).body()).get(0);
        assertThat(mine.get("status").asText()).isEqualTo("REFUNDED");
        assertThat(remainingSeats()).isEqualTo(remainingAfterPayment + 1);

        assertError(send("POST", "/api/payments/" + paymentId + "/refunds", Map.of(), userCookie),
                409, "PAYMENT_ALREADY_PROCESSED");
    }

    @Test
    void 관리자는_결제_환불_현황과_대시보드를_본다() throws Exception {
        JsonNode before = JSON.readTree(send("GET", "/api/admin/dashboard", null, adminCookie).body());
        assertThat(before.get("pendingPaymentCount").asLong()).isEqualTo(1); // 합격하고 아직 결제 안 함
        int recruiting = JSON.readTree(send("GET", "/api/admin/cohorts?status=RECRUITING", null, adminCookie)
                .body()).size();
        assertThat(before.get("recruitingCohortCount").asInt()).isEqualTo(recruiting);

        JsonNode ready = JSON.readTree(send("POST", "/api/applications/" + applicationId + "/payments", null,
                userCookie).body());
        long amount = ready.get("amount").asLong();
        send("POST", "/api/payments/confirm", Map.of("paymentKey", "pay-key",
                "orderId", ready.get("orderId").asText(), "amount", amount), userCookie);
        long paymentId = JSON.readTree(send("GET", "/api/me/payments", null, userCookie).body())
                .at("/0/paymentId").asLong();
        send("POST", "/api/payments/" + paymentId + "/refunds", Map.of(), userCookie);

        // 결제·환불 현황: 기수로 거르면 그 기수의 결제만
        HttpResponse<String> listed = send("GET", "/api/admin/payments?cohortId=" + cohortId, null, adminCookie);
        assertThat(listed.statusCode()).as(listed.body()).isEqualTo(200);
        JsonNode payments = JSON.readTree(listed.body());
        assertThat(payments.at("/summary/paymentCount").asInt()).isEqualTo(1);
        assertThat(payments.at("/summary/paidAmount").asLong()).isEqualTo(amount);
        assertThat(payments.at("/summary/refundedAmount").asLong()).isEqualTo(amount);
        assertThat(payments.at("/summary/netAmount").asLong()).isZero();
        assertThat(payments.at("/payments/0/member/loginId").asText()).isEqualTo("user01");
        assertThat(payments.at("/payments/0/status").asText()).isEqualTo("CANCELED");
        assertThat(payments.at("/payments/0/refund/reason").asText()).isEqualTo("회원 요청");

        JsonNode after = JSON.readTree(send("GET", "/api/admin/dashboard", null, adminCookie).body());
        assertThat(after.get("pendingPaymentCount").asLong()).isZero();
        assertThat(after.get("weeklyRefundCount").asLong()).isEqualTo(1);
        assertThat(after.at("/recentPayments/0/paymentId").asLong()).isEqualTo(paymentId);
        for (JsonNode cohort : after.get("recruitingCohorts")) {
            if (cohort.get("cohortId").asLong() == cohortId) {
                assertThat(cohort.get("applicationCount").asLong()).isEqualTo(1);
                assertThat(cohort.get("confirmedCount").asLong()).isZero(); // 환불했으므로
            }
        }

        assertError(send("GET", "/api/admin/payments?cohortId=9999", null, adminCookie), 404, "NOT_FOUND");
        assertError(send("GET", "/api/admin/payments", null, userCookie), 403, "FORBIDDEN");
        assertError(send("GET", "/api/admin/dashboard", null, userCookie), 403, "FORBIDDEN");
    }

    @Test
    void 금액을_바꿔_승인을_요청하면_400_PAYMENT_AMOUNT_MISMATCH() throws Exception {
        JsonNode ready = JSON.readTree(send("POST", "/api/applications/" + applicationId + "/payments", null,
                userCookie).body());

        assertError(send("POST", "/api/payments/confirm", Map.of(
                "paymentKey", "pay-key", "orderId", ready.get("orderId").asText(), "amount", 100), userCookie),
                400, "PAYMENT_AMOUNT_MISMATCH");
        assertThat(gateway.confirmCalls()).isEmpty();
    }

    @Test
    void 승인_요청에_값이_빠지면_400_INVALID_INPUT() throws Exception {
        assertError(send("POST", "/api/payments/confirm", Map.of("orderId", "CF-1", "amount", 1000), userCookie),
                400, "INVALID_INPUT");
    }

    @Test
    void 로그인하지_않으면_결제할_수_없고_남의_지원서는_403() throws Exception {
        assertError(send("POST", "/api/applications/" + applicationId + "/payments", null, null),
                401, "UNAUTHORIZED");

        String otherCookie = signUpAndLogin("user02");
        assertError(send("POST", "/api/applications/" + applicationId + "/payments", null, otherCookie),
                403, "FORBIDDEN");
    }

    // ---- 도우미 ----

    private int remainingSeats() throws Exception {
        JsonNode cohorts = JSON.readTree(send("GET", "/api/courses/1", null, null).body()).get("cohorts");
        for (JsonNode cohort : cohorts) {
            if (cohort.get("id").asLong() == cohortId) {
                return cohort.get("remainingSeats").asInt();
            }
        }
        throw new IllegalStateException("기수를 찾지 못함");
    }

    private String signUpAndLogin(String loginId) throws Exception {
        send("POST", "/api/auth/signup", Map.of("loginId", loginId, "password", "password1",
                "email", loginId + "@example.com", "name", "김서연", "phone", "010-1234-5678",
                "zipCode", "06236", "address", "서울시 강남구"), null);
        return login(loginId, "password1");
    }

    private String login(String loginId, String password) throws Exception {
        HttpResponse<String> login = send("POST", "/api/auth/login",
                Map.of("loginId", loginId, "password", password), null);
        String setCookie = login.headers().firstValue("Set-Cookie").orElseThrow();
        return setCookie.substring(0, setCookie.indexOf(';'));
    }

    private HttpResponse<String> send(String method, String path, Object body, String cookie) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + path))
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        if (!method.equals("GET")) {
            builder.header("Content-Type", "application/json");
        }
        if (cookie != null) {
            builder.header("Cookie", cookie);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void assertError(HttpResponse<String> response, int status, String code) throws Exception {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("code").asText()).isEqualTo(code);
        assertThat(body.get("message").asText()).isNotBlank();
    }
}
