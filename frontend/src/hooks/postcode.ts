// 카카오(다음) 우편번호 서비스. 무료이고 API 키가 필요 없다.
// 안내: https://postcode.map.kakao.com/guide
// 스크립트는 npm 패키지가 아니라 카카오 CDN에서 필요할 때(회원가입 화면) 한 번만 불러온다.

const SCRIPT_URL = "https://t1.kakaocdn.net/mapjsapi/bundle/postcode/prod/postcode.v2.js";

/** 사용자가 주소를 골랐을 때 서비스가 넘겨주는 값 중 이 프로젝트에서 쓰는 것 */
export type PostcodeResult = {
  /** 새 우편번호 5자리 */
  zonecode: string;
  /** 도로명 주소 */
  roadAddress: string;
  /** 지번 주소 */
  jibunAddress: string;
  /** 사용자가 고른 주소 종류: R(도로명) / J(지번) */
  userSelectedType: "R" | "J";
  /** 건물 이름 (예: 역삼아이파크) */
  buildingName: string;
  /** 공동주택 여부: Y / N */
  apartment: "Y" | "N";
};

type PostcodeOptions = {
  oncomplete: (data: PostcodeResult) => void;
  width?: string;
  height?: string;
};

type PostcodeInstance = {
  embed: (element: HTMLElement) => void;
};

declare global {
  interface Window {
    kakao?: { Postcode?: new (options: PostcodeOptions) => PostcodeInstance };
  }
}

let loading: Promise<void> | null = null;

/** 스크립트를 한 번만 불러온다. 실패하면 다음 호출에서 다시 시도한다. */
export function loadPostcode(): Promise<void> {
  if (window.kakao?.Postcode) return Promise.resolve();
  if (loading) return loading;

  loading = new Promise<void>((resolve, reject) => {
    const script = document.createElement("script");
    script.src = SCRIPT_URL;
    script.async = true;
    script.onload = () => resolve();
    script.onerror = () => {
      script.remove();
      loading = null;
      reject(new Error("우편번호 서비스를 불러오지 못했어요."));
    };
    document.head.appendChild(script);
  });
  return loading;
}

/** element 안에 주소 검색 화면을 띄운다. */
export async function embedPostcode(element: HTMLElement, onComplete: (data: PostcodeResult) => void) {
  await loadPostcode();
  const Postcode = window.kakao?.Postcode;
  if (!Postcode) {
    throw new Error("우편번호 서비스를 불러오지 못했어요.");
  }
  new Postcode({ oncomplete: onComplete, width: "100%", height: "100%" }).embed(element);
}

/**
 * 저장할 기본 주소. 사용자가 고른 종류(도로명/지번)를 따르고,
 * 도로명 주소인 공동주택은 건물 이름을 괄호로 붙인다. (예: 서울 강남구 테헤란로 1 (역삼아이파크))
 */
export function toAddress(data: PostcodeResult): string {
  if (data.userSelectedType === "J") {
    return data.jibunAddress;
  }
  return data.apartment === "Y" && data.buildingName ? `${data.roadAddress} (${data.buildingName})` : data.roadAddress;
}
