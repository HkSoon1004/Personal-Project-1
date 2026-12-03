import type { PaymentStatus, RefundRecord } from "../api/payments";

// 결제 상태를 화면 문구로 바꾼다. 마이페이지 결제·환불 내역과 관리자 결제·환불 현황이 함께 쓴다.

export type PaymentDisplayStatus = "DONE" | "PARTIAL_CANCELED" | "CANCELED" | "REFUND_FAILED";

export const PAYMENT_DISPLAY_LABEL: Record<PaymentDisplayStatus, string> = {
  DONE: "결제 완료",
  PARTIAL_CANCELED: "부분 환불",
  CANCELED: "환불 완료",
  REFUND_FAILED: "환불 실패",
};

/** 결제 완료인데 마지막 환불이 실패했으면 "환불 실패"로 본다. 내역에는 승인된 결제(DONE·환불)만 온다. */
export function paymentDisplayStatus(status: PaymentStatus, refund: RefundRecord | null): PaymentDisplayStatus {
  if (status === "PARTIAL_CANCELED" || status === "CANCELED") return status;
  return refund?.status === "FAILED" ? "REFUND_FAILED" : "DONE";
}
