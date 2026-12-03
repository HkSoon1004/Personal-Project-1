import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { confirmPayment, fetchMyPayments, preparePayment, requestRefund } from "../api/payments";

// 결제 요청. 결제가 끝나면 지원서 상태(수강 확정)와 남은 자리가 바뀌므로 관련 데이터를 새로 받게 한다.

export function usePreparePayment() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: preparePayment,
    // 자리를 잡았으므로 과정 화면의 남은 자리 수가 바뀐다.
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["courses"] }),
  });
}

export function useConfirmPayment() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: confirmPayment,
    onSettled: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ["me", "applications"] }),
        queryClient.invalidateQueries({ queryKey: ["me", "payments"] }),
        queryClient.invalidateQueries({ queryKey: ["courses"] }),
      ]),
  });
}

/** 내 결제·환불 내역 (마이페이지) */
export function useMyPayments() {
  return useQuery({ queryKey: ["me", "payments"], queryFn: fetchMyPayments, staleTime: 0 });
}

/** 환불 요청. 끝나면 결제 내역·지원 현황(환불 완료)·남은 자리가 바뀐다. */
export function useRefund() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ paymentId, reason }: { paymentId: number; reason: string }) => requestRefund(paymentId, reason),
    onSettled: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ["me", "payments"] }),
        queryClient.invalidateQueries({ queryKey: ["me", "applications"] }),
        queryClient.invalidateQueries({ queryKey: ["courses"] }),
      ]),
  });
}

// 결제창에서 돌아왔을 때 "다시 결제하기"가 어느 지원서로 가야 하는지 기억해 둔다.
// (실패 주소에는 토스가 붙여 주는 값만 있어서 지원서 id를 알 수 없다)
const PAYING_APPLICATION_KEY = "careerfit.payingApplicationId";

export function rememberPayingApplication(applicationId: number) {
  sessionStorage.setItem(PAYING_APPLICATION_KEY, String(applicationId));
}

/** 마지막으로 결제를 시작한 지원서 id. 없으면 null */
export function payingApplicationId(): number | null {
  const id = Number(sessionStorage.getItem(PAYING_APPLICATION_KEY));
  return Number.isInteger(id) && id > 0 ? id : null;
}
