import type { ApplicationChannel, ApplicationStatus } from "../api/applications";

// 지원서를 화면에 보여 줄 때 쓰는 이름표 (지원서 작성·마이페이지·관리자 심사가 함께 쓴다)

export const APPLICATION_STATUS_LABEL: Record<ApplicationStatus, string> = {
  SUBMITTED: "심사중",
  ACCEPTED: "합격 · 결제대기",
  CONFIRMED: "수강 확정",
  COMPLETED: "수료",
  CANCELED: "지원 취소",
  REJECTED: "불합격",
  EXPIRED: "기한 만료",
  REFUNDED: "환불 완료",
};

/** 유입 경로 선택지 (U-05 시안 순서) */
export const CHANNELS: ApplicationChannel[] = ["SEARCH", "SNS", "REFERRAL"];

export const CHANNEL_LABEL: Record<ApplicationChannel, string> = {
  SEARCH: "검색 (네이버 · 구글)",
  SNS: "SNS · 개발자 커뮤니티",
  REFERRAL: "지인 및 수료생 추천",
};

/**
 * 폐강된 기수의 심사중·합격 지원서. 지원서 상태는 그대로 두고(2026-12-04 결정) 화면에서 "폐강"으로 보여 준다.
 * 이 지원서는 심사·결제가 막혀 있다. (수강 확정자는 전액 환불되어 "환불 완료"가 된다)
 */
export const isClosedByCohortCancel = (application: { status: ApplicationStatus; cohort: { status: string } }) =>
  application.cohort.status === "CANCELED" &&
  (application.status === "SUBMITTED" || application.status === "ACCEPTED");

/** 화면에 보여 줄 지원서 상태 이름 (폐강된 기수의 진행 중 지원서는 "폐강") */
export const applicationLabel = (application: { status: ApplicationStatus; cohort: { status: string } }) =>
  isClosedByCohortCancel(application) ? "폐강" : APPLICATION_STATUS_LABEL[application.status];

/** 끝난 지원서: 마이페이지에서 흐리게 보여 준다. */
export const isFinished = (status: ApplicationStatus) =>
  status === "CANCELED" || status === "REJECTED" || status === "EXPIRED" || status === "REFUNDED";

/**
 * 서버가 보낸 서울 기준 시각 "2026-12-05T14:05:11"을 실제 시점(밀리초)으로 바꾼다.
 * 문자열에 시간대가 없어서 그대로 Date에 넣으면 사용자 컴퓨터의 시간대로 해석되므로 +09:00을 붙인다.
 * 초 아래 자릿수가 붙어 와도 읽을 수 있게 초까지만(19글자) 쓴다.
 */
export const seoulTimeToMillis = (value: string) => Date.parse(`${value.slice(0, 19)}+09:00`);

/** 남은 시간 "47:52:10" (시간은 24를 넘을 수 있다). 지났으면 "00:00:00" */
export function formatRemaining(millis: number): string {
  const total = Math.max(0, Math.floor(millis / 1000));
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${pad(Math.floor(total / 3600))}:${pad(Math.floor((total % 3600) / 60))}:${pad(total % 60)}`;
}
