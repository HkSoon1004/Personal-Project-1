package com.careerfit.payment.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerfit.global.json.ObjectMappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 토스 호출 코드가 요청을 올바르게 만들고 응답을 올바르게 읽는지, 내 컴퓨터에 띄운 가짜 토스 서버로 확인한다.
 * (진짜 토스 API는 부르지 않는다)
 */
class TossPaymentGatewayTest {

    private static final ObjectMapper JSON = ObjectMappers.create();

    private HttpServer fakeToss;
    private final AtomicReference<String> receivedPath = new AtomicReference<>();
    private final AtomicReference<String> receivedAuthorization = new AtomicReference<>();
    private final AtomicReference<String> receivedIdempotencyKey = new AtomicReference<>();
    private final AtomicReference<JsonNode> receivedBody = new AtomicReference<>();
    private volatile int responseStatus = 200;
    private volatile String responseBody = "{}";

    private TossPaymentGateway gateway;

    @BeforeEach
    void startFakeToss() throws IOException {
        fakeToss = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fakeToss.createContext("/", exchange -> {
            receivedPath.set(exchange.getRequestURI().getPath());
            receivedAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            receivedIdempotencyKey.set(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
            receivedBody.set(JSON.readTree(exchange.getRequestBody()));
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(responseStatus, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        fakeToss.start();
        URI baseUri = URI.create("http://127.0.0.1:" + fakeToss.getAddress().getPort());
        gateway = new TossPaymentGateway("test_sk_secret", baseUri, JSON);
    }

    @AfterEach
    void stopFakeToss() {
        fakeToss.stop(0);
    }

    @Test
    void 승인_요청은_시크릿_키로_인증하고_결제_키_주문_번호_금액을_보낸다() {
        responseBody = """
                {"paymentKey":"pay-key","orderId":"CF-1","status":"DONE","method":"카드",
                 "approvedAt":"2026-12-03T10:00:05+09:00","totalAmount":1000000}
                """;

        PgApproval approval = gateway.confirm("pay-key", "CF-1", 1_000_000L);

        String expectedAuth = "Basic " + Base64.getEncoder()
                .encodeToString("test_sk_secret:".getBytes(StandardCharsets.UTF_8));
        assertThat(receivedPath.get()).isEqualTo("/v1/payments/confirm");
        assertThat(receivedAuthorization.get()).isEqualTo(expectedAuth);
        assertThat(receivedBody.get().get("paymentKey").asText()).isEqualTo("pay-key");
        assertThat(receivedBody.get().get("orderId").asText()).isEqualTo("CF-1");
        assertThat(receivedBody.get().get("amount").asLong()).isEqualTo(1_000_000L);

        assertThat(approval.paymentKey()).isEqualTo("pay-key");
        assertThat(approval.method()).isEqualTo("카드");
        assertThat(approval.approvedAt()).isEqualTo(LocalDateTime.of(2026, 12, 3, 10, 0, 5));
    }

    @Test
    void 토스가_거절하면_오류_코드와_메시지를_담은_예외를_던진다() {
        responseStatus = 400;
        responseBody = """
                {"code":"REJECT_CARD_COMPANY","message":"카드사에서 거절했습니다."}
                """;

        assertThatThrownBy(() -> gateway.confirm("pay-key", "CF-1", 1_000_000L))
                .isInstanceOfSatisfying(PaymentGatewayException.class, e -> {
                    assertThat(e.code()).isEqualTo("REJECT_CARD_COMPANY");
                    assertThat(e.getMessage()).isEqualTo("카드사에서 거절했습니다.");
                    assertThat(e.uncertain()).isFalse();
                });
    }

    @Test
    void 연결하지_못하면_결과를_알_수_없는_실패로_본다() {
        fakeToss.stop(0); // 서버가 응답하지 않는 상황

        assertThatThrownBy(() -> gateway.confirm("pay-key", "CF-1", 1_000_000L))
                .isInstanceOfSatisfying(PaymentGatewayException.class, e -> assertThat(e.uncertain()).isTrue());
    }

    @Test
    void 부분_취소는_취소_금액을_보내고_전액_취소는_보내지_않는다() {
        gateway.cancel("pay-key", "환불 요청", 300_000L, null);
        assertThat(receivedPath.get()).isEqualTo("/v1/payments/pay-key/cancel");
        assertThat(receivedBody.get().get("cancelReason").asText()).isEqualTo("환불 요청");
        assertThat(receivedBody.get().get("cancelAmount").asLong()).isEqualTo(300_000L);

        gateway.cancel("pay-key", "결제 처리 중 서버 오류", null, null);
        assertThat(receivedBody.get().has("cancelAmount")).isFalse();
    }

    @Test
    void 멱등_키가_있으면_Idempotency_Key_헤더로_보내고_없으면_보내지_않는다() {
        gateway.cancel("pay-key", "환불 요청", null, "refund-CF-1-7");
        assertThat(receivedIdempotencyKey.get()).isEqualTo("refund-CF-1-7");

        gateway.cancel("pay-key", "결제 처리 중 서버 오류", null, null);
        assertThat(receivedIdempotencyKey.get()).isNull();
    }
}
