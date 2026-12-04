import type { PaymentStatus, RefundRecord } from "../api/payments";

// 결제 상태를 화면 문구로 바꾼다. 마이페이지 결제·환불 내역과 관리자 결제·환불 현황이 함께 쓴다.

/**
 * - REFUND_PENDING: 환불을 요청했고 아직 끝나지 않음 (결제사 오류로 자동 재시도를 기다리는 중 포함)
 * - REFUND_ACTION_NEEDED: 자동 재시도 3번이 모두 실패해 관리자가 처리해야 함
 */
export type PaymentDisplayStatus = "DONE" | "PARTIAL_CANCELED" | "CANCELED" | "REFUND_PENDING" | "REFUND_ACTION_NEEDED";

export const PAYMENT_DISPLAY_LABEL: Record<PaymentDisplayStatus, string> = {
  DONE: "결제 완료",
  PARTIAL_CANCELED: "부분 환불",
  CANCELED: "환불 완료",
  REFUND_PENDING: "환불 처리 중",
  REFUND_ACTION_NEEDED: "처리 필요",
};

/** 결제 완료인데 마지막 환불이 아직 끝나지 않았으면 "환불 처리 중" 또는 "처리 필요"로 본다. */
export function paymentDisplayStatus(status: PaymentStatus, refund: RefundRecord | null): PaymentDisplayStatus {
  if (status === "PARTIAL_CANCELED" || status === "CANCELED") return status;
  if (refund?.status === "FAILED" && refund.needsAction) return "REFUND_ACTION_NEEDED";
  if (refund?.status === "FAILED" || refund?.status === "REQUESTED") return "REFUND_PENDING";
  return "DONE";
}

/** 회원에게 보여 줄 문구. "처리 필요"는 관리자용이라 회원에게는 "환불 처리 중"으로 보인다. */
export function memberPaymentLabel(display: PaymentDisplayStatus): string {
  return PAYMENT_DISPLAY_LABEL[display === "REFUND_ACTION_NEEDED" ? "REFUND_PENDING" : display];
}
