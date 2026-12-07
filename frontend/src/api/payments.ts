import { apiFetch } from "./client";

// 결제 API (docs/api.md "결제")
// 흐름: 결제 준비(자리 선점) → 토스 결제창 → /payments/success로 돌아옴 → 결제 승인

/** 결제 준비 응답. 이 값으로 토스 결제창을 띄운다. */
export type PaymentReady = {
  paymentId: number;
  applicationId: number;
  /** 서버가 만든 주문 번호 */
  orderId: string;
  /** 결제창에 보일 상품 이름 (예: "백엔드 자바 스프링 부트캠프 12기") */
  orderName: string;
  /** 결제 금액 (원). 서버가 정한 값이다 */
  amount: number;
  /** 자리 선점 만료 시각 "2026-12-03T10:10:00" (서울 기준) */
  reservedUntil: string;
};

export type PaymentStatus = "READY" | "DONE" | "PARTIAL_CANCELED" | "CANCELED" | "FAILED" | "EXPIRED";

/** 결제 승인 결과 */
export type Payment = {
  paymentId: number;
  applicationId: number;
  orderId: string;
  orderName: string;
  amount: number;
  status: PaymentStatus;
  /** 결제 수단 (예: "카드", "간편결제") */
  method: string | null;
  approvedAt: string | null;
  /** 승인되면 CONFIRMED (수강 확정) */
  applicationStatus: string;
};

/** 결제창이 성공 주소로 돌려준 값 */
export type PaymentConfirmInput = {
  paymentKey: string;
  orderId: string;
  amount: number;
};

/** 결제 금액 미리 보기: 정가 → 얼리버드 → 쿠폰 순서로 계산한 금액 (FR-EXT-02, 03) */
export type PaymentQuote = {
  regularPrice: number;
  /** 얼리버드 할인. 얼리버드 기간이 아니면 0 */
  earlyBirdDiscount: number;
  /** 얼리버드 기간이면 마감 시각 */
  earlyBirdEndAt: string | null;
  /** 적용한 쿠폰 코드 (대문자). 쿠폰이 없으면 null */
  couponCode: string | null;
  couponName: string | null;
  couponDiscount: number;
  /** 최종 결제 금액 */
  amount: number;
};

/** 결제 금액 미리 보기. 쓸 수 없는 쿠폰이면 400 COUPON_NOT_AVAILABLE과 이유가 온다. */
export function fetchPaymentQuote(applicationId: number, couponCode: string | null) {
  const query = couponCode ? `?couponCode=${encodeURIComponent(couponCode)}` : "";
  return apiFetch<PaymentQuote>(`/api/applications/${applicationId}/payment-quote${query}`);
}

/** 결제 준비: 자리를 10분 동안 선점하고 주문 번호·금액을 받는다. 금액은 서버가 쿠폰까지 계산해 정한다. */
export function preparePayment({ applicationId, couponCode }: { applicationId: number; couponCode: string | null }) {
  return apiFetch<PaymentReady>(`/api/applications/${applicationId}/payments`, {
    method: "POST",
    body: { couponCode },
  });
}

/** 결제 승인: 서버가 금액을 확인하고 토스 승인을 호출한다. 같은 요청을 다시 보내도 결과는 같다. */
export function confirmPayment(input: PaymentConfirmInput) {
  return apiFetch<Payment>("/api/payments/confirm", { method: "POST", body: input });
}

// ---- 결제·환불 내역, 환불 (docs/api.md "환불") ----

export type RefundStatus = "REQUESTED" | "DONE" | "FAILED";

export type RefundRecord = {
  /** 환불 id (관리자 "다시 시도"에 쓴다) */
  id: number;
  amount: number;
  reason: string;
  status: RefundStatus;
  requestedAt: string;
  refundedAt: string | null;
  /** 다시 시도한 횟수 (자동은 최대 3번) */
  retryCount: number;
  /** 자동 재시도를 모두 실패해 관리자가 처리해야 하는지 */
  needsAction: boolean;
};

/** 마이페이지 결제·환불 내역의 결제 한 건 */
export type MyPayment = {
  paymentId: number;
  applicationId: number;
  orderId: string;
  orderName: string;
  amount: number;
  method: string | null;
  /** DONE(결제 완료) / PARTIAL_CANCELED(부분 환불) / CANCELED(전액 환불) */
  status: PaymentStatus;
  approvedAt: string | null;
  /** 지금 환불하면 돌려받는 금액. 결제 완료(DONE)이고 처리 중인 환불이 없을 때만 값이 있고, 0이면 환불할 수 없다 */
  refundableAmount: number | null;
  /** 적용되는 환불 규정 (예: "개강 전 · 결제액 전액 환불"). DONE일 때만 */
  refundRule: string | null;
  /** 마지막 환불 기록 */
  refund: RefundRecord | null;
};

export function fetchMyPayments() {
  return apiFetch<MyPayment[]>("/api/me/payments");
}

/** 환불 요청. 사유를 비우면 서버가 "회원 요청"으로 저장한다. */
export function requestRefund(paymentId: number, reason: string) {
  return apiFetch<MyPayment>(`/api/payments/${paymentId}/refunds`, { method: "POST", body: { reason } });
}
