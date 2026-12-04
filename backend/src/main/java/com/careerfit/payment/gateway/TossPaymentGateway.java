package com.careerfit.payment.gateway;

import com.careerfit.global.time.Clocks;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 토스페이먼츠 코어 API 호출 (https://docs.tosspayments.com/reference).
 * 라이브러리 없이 JDK의 HttpClient로 호출한다.
 *
 * 인증: 시크릿 키 뒤에 ":"를 붙여 Base64로 인코딩한 값을 "Authorization: Basic ..." 헤더에 넣는다.
 * 시크릿 키는 환경 변수(TOSS_SECRET_KEY)로만 받고, 로그에 남기지 않는다.
 */
public class TossPaymentGateway implements PaymentGateway {

    public static final URI DEFAULT_BASE_URI = URI.create("https://api.tosspayments.com");

    /** 승인은 카드사까지 다녀오므로 넉넉히 기다린다. 이 시간을 넘기면 결과를 알 수 없는(uncertain) 실패로 본다. */
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final String authorization;
    private final URI baseUri;
    private final ObjectMapper objectMapper;

    /**
     * @param baseUri 보통 DEFAULT_BASE_URI. 테스트에서는 가짜 서버 주소를 넣는다.
     */
    public TossPaymentGateway(String secretKey, URI baseUri, ObjectMapper objectMapper) {
        this.authorization = "Basic " + Base64.getEncoder()
                .encodeToString((secretKey + ":").getBytes(StandardCharsets.UTF_8));
        this.baseUri = baseUri;
        this.objectMapper = objectMapper;
    }

    @Override
    public PgApproval confirm(String paymentKey, String orderId, long amount) {
        JsonNode body = post("/v1/payments/confirm",
                Map.of("paymentKey", paymentKey, "orderId", orderId, "amount", amount));
        return new PgApproval(
                body.path("paymentKey").asText(paymentKey),
                body.path("method").asText(null),
                toSeoulTime(body.path("approvedAt").asText(null)));
    }

    @Override
    public void cancel(String paymentKey, String reason, Long cancelAmount, String idempotencyKey) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("cancelReason", reason);
        if (cancelAmount != null) {
            request.put("cancelAmount", cancelAmount);
        }
        post("/v1/payments/" + URLEncoder.encode(paymentKey, StandardCharsets.UTF_8) + "/cancel", request,
                idempotencyKey);
    }

    private JsonNode post(String path, Map<String, ?> requestBody) {
        return post(path, requestBody, null);
    }

    /** idempotencyKey가 있으면 토스의 Idempotency-Key 헤더로 보낸다. 토스는 같은 키의 요청을 한 번만 처리한다. */
    private JsonNode post(String path, Map<String, ?> requestBody, String idempotencyKey) {
        HttpRequest request;
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(baseUri.resolve(path))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Authorization", authorization)
                    .header("Content-Type", "application/json");
            if (idempotencyKey != null) {
                builder.header("Idempotency-Key", idempotencyKey);
            }
            request = builder
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(requestBody)))
                    .build();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("PG 요청 본문을 만들지 못했습니다.", e);
        }

        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            // 연결 실패, 시간 초과: 토스가 요청을 처리했는지 알 수 없다.
            throw new PaymentGatewayException("NETWORK_ERROR", "결제사와 통신하지 못했습니다.", true, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PaymentGatewayException("INTERRUPTED", "결제사 응답을 기다리다 중단되었습니다.", true, e);
        }

        JsonNode body = readBody(response.body());
        if (response.statusCode() / 100 != 2) {
            // 토스 오류 응답 형식: { "code": "...", "message": "..." }. message는 사용자에게 보여 줘도 되는 문장이다.
            throw new PaymentGatewayException(
                    body.path("code").asText("PG_ERROR"),
                    body.path("message").asText("결제사에서 요청을 거절했습니다."),
                    response.statusCode() >= 500);
        }
        return body;
    }

    private JsonNode readBody(String body) {
        try {
            return objectMapper.readTree(body == null || body.isBlank() ? "{}" : body);
        } catch (JsonProcessingException e) {
            return objectMapper.createObjectNode();
        }
    }

    /** 토스의 시각("2026-12-03T10:00:05+09:00")을 서울 시각으로 바꾸고 초 단위로 자른다. */
    private static LocalDateTime toSeoulTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return OffsetDateTime.parse(value).atZoneSameInstant(Clocks.SEOUL).toLocalDateTime()
                .truncatedTo(ChronoUnit.SECONDS);
    }
}
