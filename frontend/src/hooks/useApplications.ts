import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  cancelApplication,
  fetchApplication,
  fetchCohort,
  fetchMyApplications,
  submitApplication,
  type ApplicationInput,
} from "../api/applications";

// 지원서 데이터. 회원마다 다른 데이터는 queryKey를 ["me", ...]로 시작한다.
// 로그아웃하면 AuthProvider가 ["me"]로 시작하는 데이터를 모두 지워서, 다음에 로그인한 회원에게 보이지 않게 한다.

const isValidId = (id: number) => Number.isInteger(id) && id > 0;

/** 기수 하나와 그 과정 (U-05). 누구나 볼 수 있는 데이터라 ["cohorts", ...]를 쓴다. */
export function useCohort(cohortId: number) {
  return useQuery({
    queryKey: ["cohorts", cohortId],
    queryFn: () => fetchCohort(cohortId),
    enabled: isValidId(cohortId),
  });
}

/** 내 지원 현황. enabled가 false면(비로그인) 요청하지 않는다. */
export function useMyApplications(enabled = true) {
  return useQuery({ queryKey: ["me", "applications"], queryFn: fetchMyApplications, staleTime: 0, enabled });
}

export function useApplication(applicationId: number) {
  return useQuery({
    queryKey: ["me", "applications", applicationId],
    queryFn: () => fetchApplication(applicationId),
    enabled: isValidId(applicationId),
  });
}

export function useSubmitApplication() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ cohortId, input }: { cohortId: number; input: ApplicationInput }) =>
      submitApplication(cohortId, input),
    onSuccess: (saved) => {
      // 지원 완료 화면이 다시 요청하지 않도록 받은 지원서를 넣어 두고, 내 지원 현황은 새로 받게 한다.
      queryClient.setQueryData(["me", "applications", saved.id], saved);
      return queryClient.invalidateQueries({ queryKey: ["me", "applications"], exact: true });
    },
  });
}

export function useCancelApplication() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: cancelApplication,
    onSuccess: (canceled) => {
      queryClient.setQueryData(["me", "applications", canceled.id], canceled);
      return queryClient.invalidateQueries({ queryKey: ["me", "applications"], exact: true });
    },
  });
}
