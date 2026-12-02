// 회원 정보를 화면에 보여 줄 때 쓰는 도우미

/** "01012345678" → "010-1234-5678". 서버는 숫자만 저장하므로 보여 줄 때 하이픈을 넣는다. */
export function formatPhone(digits: string): string {
  if (digits.length === 11) return `${digits.slice(0, 3)}-${digits.slice(3, 7)}-${digits.slice(7)}`;
  if (digits.length === 10) return `${digits.slice(0, 3)}-${digits.slice(3, 6)}-${digits.slice(6)}`;
  return digits;
}
