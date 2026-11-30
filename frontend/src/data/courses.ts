// 과정·기수 예시 데이터 (API 연동 전 임시 데이터)
// 과정 상세(U-03)와 메인 "지금 모집 중인 과정"이 이 파일을 함께 쓴다.
// 백엔드가 생기면 GET /api/courses, /api/courses/{id} 응답으로 바꾼다.
// 날짜는 Asia/Seoul 기준 문자열, 금액은 원 단위 정수다.

export type CohortStatus = "RECRUITING" | "UPCOMING" | "CLOSED";

export type Cohort = {
  /** 지원서 경로(/cohorts/{id}/apply)에 쓰는 기수 ID (예시 값) */
  id: number;
  no: number;
  status: CohortStatus;
  funding: "자비" | "국비지원";
  recruitStart: string;
  recruitEnd: string;
  startDate: string;
  endDate: string;
  capacity: number;
  /** 남은 자리 */
  left: number;
  price: number;
  /** 모집 마감까지 남은 일수 (2026-11-30 기준 예시 값. API 연동 시 마감 시각으로 계산) */
  dday?: number;
};

export type Course = {
  slug: string;
  category: string;
  title: string;
  summary: string;
  lead: string;
  highlights: { label: string; value: string }[];
  introBody: string;
  tools: string[];
  curriculum: { period: string; title: string; desc: string }[];
  target: string;
  cohorts: Cohort[];
};

export const COHORT_STATUS_LABEL: Record<CohortStatus, string> = {
  RECRUITING: "모집중",
  UPCOMING: "모집예정",
  CLOSED: "모집 마감",
};

export const formatPrice = (won: number) => `${won.toLocaleString("ko-KR")}원`;

export const COURSES: Course[] = [
  {
    slug: "backend-spring-12",
    category: "백엔드",
    title: "백엔드 자바 스프링 부트캠프",
    summary: "대용량 트래픽 처리와 MSA 설계까지 실무 아키텍처 완성",
    lead: "Java, Spring Boot, JPA를 기반으로 대용량 트래픽 처리와 MSA 설계까지 현업 시니어 코드 리뷰로 완성하는 6개월 집중 과정입니다.",
    highlights: [
      { label: "실습 중심 커리큘럼", value: "640시간" },
      { label: "시니어 PR 리뷰", value: "주 2회" },
      { label: "팀 파이널 프로젝트", value: "6주" },
    ],
    introBody:
      "단순 CRUD 구현을 넘어 동시성 제어, 인덱스 튜닝, 분산 락, CI/CD 파이프라인 구축까지 실무에서 마주하는 문제를 직접 해결하며 성장합니다.",
    tools: ["Java 21", "Spring Boot", "JPA", "MySQL", "Redis", "Docker", "AWS"],
    curriculum: [
      { period: "1~2개월차", title: "Java 핵심과 객체지향 설계", desc: "컬렉션 프레임워크, 제네릭, 함수형 프로그래밍 및 JUnit5 기반 TDD 실전 훈련을 진행합니다." },
      { period: "3~4개월차", title: "Spring Boot, JPA & DB 튜닝", desc: "트랜잭션 격리 수준, N+1 문제 해결, Redis 캐싱 및 대용량 쿼리 최적화를 학습합니다." },
      { period: "5~6개월차", title: "실무 팀 프로젝트 및 배포", desc: "프론트엔드·디자이너와 협업하여 실제 커머스 서비스를 설계·배포하고 부하 테스트를 수행합니다." },
    ],
    target: "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, 기초 프로그래밍 문법을 이해한 예비 백엔드 개발자를 대상으로 합니다.",
    cohorts: [
      { id: 12, no: 12, status: "RECRUITING", funding: "자비", recruitStart: "2026.11.20", recruitEnd: "2026.12.15", startDate: "2027.01.04", endDate: "2027.06.25", capacity: 30, left: 8, price: 4_200_000, dday: 15 },
      { id: 13, no: 13, status: "UPCOMING", funding: "국비지원", recruitStart: "2027.01.25", recruitEnd: "2027.02.19", startDate: "2027.03.02", endDate: "2027.08.20", capacity: 30, left: 30, price: 4_200_000 },
    ],
  },
  {
    slug: "frontend-react-09",
    category: "프론트엔드",
    title: "프론트엔드 React & TS 부트캠프",
    summary: "성능 최적화와 디자인 시스템 구축 중심의 웹 엔지니어링",
    lead: "TypeScript와 React로 상태 관리, 렌더링 성능 최적화, 디자인 시스템 구축까지 실무 프론트엔드 엔지니어링을 익히는 6개월 과정입니다.",
    highlights: [
      { label: "실습 중심 커리큘럼", value: "640시간" },
      { label: "시니어 코드 리뷰", value: "주 2회" },
      { label: "팀 파이널 프로젝트", value: "6주" },
    ],
    introBody:
      "화면을 '그리는' 수준을 넘어 브라우저 렌더링 원리를 이해하고, 측정 가능한 성능 개선과 재사용 가능한 컴포넌트 설계로 팀의 생산성을 높이는 개발자로 성장합니다.",
    tools: ["TypeScript", "React", "TanStack Query", "Vite", "Tailwind CSS", "Storybook", "Playwright"],
    curriculum: [
      { period: "1~2개월차", title: "JavaScript·TypeScript와 브라우저 원리", desc: "이벤트 루프, 렌더링 파이프라인, 타입 설계를 익히고 바닐라 JS로 SPA를 직접 만들어 봅니다." },
      { period: "3~4개월차", title: "React 심화와 성능 최적화", desc: "서버 상태 관리, 렌더링 최적화, Core Web Vitals 측정과 개선을 실습합니다." },
      { period: "5~6개월차", title: "디자인 시스템과 팀 프로젝트 배포", desc: "디자이너와 함께 컴포넌트 라이브러리를 만들고, 테스트와 CI/CD를 갖춘 서비스를 배포합니다." },
    ],
    target: "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, HTML·CSS·JavaScript 기초 문법을 익힌 예비 프론트엔드 개발자를 대상으로 합니다.",
    cohorts: [
      { id: 109, no: 9, status: "RECRUITING", funding: "자비", recruitStart: "2026.11.25", recruitEnd: "2026.12.20", startDate: "2027.01.11", endDate: "2027.07.02", capacity: 30, left: 12, price: 3_800_000, dday: 20 },
    ],
  },
  {
    slug: "uiux-design-07",
    category: "UI/UX 디자인",
    title: "프로덕트 UI/UX 디자인 부트캠프",
    summary: "문제 정의부터 디자인 시스템, 개발 협업까지 실전 포트폴리오",
    lead: "사용자 리서치로 문제를 정의하고, 디자인 시스템과 개발 협업까지 경험하며 실무형 포트폴리오를 완성하는 6개월 과정입니다.",
    highlights: [
      { label: "실습 중심 커리큘럼", value: "600시간" },
      { label: "현직 디자이너 크리틱", value: "주 1회" },
      { label: "완성 포트폴리오", value: "3개" },
    ],
    introBody:
      "예쁜 화면보다 '왜 이 화면인가'를 설명할 수 있는 디자이너를 목표로 합니다. 리서치 근거, 설계 의도, 개발 핸드오프까지 포트폴리오에 그대로 담습니다.",
    tools: ["Figma", "FigJam", "디자인 토큰", "Maze", "Notion", "Jira"],
    curriculum: [
      { period: "1~2개월차", title: "UX 리서치와 문제 정의", desc: "사용자 인터뷰, 페르소나, 고객 여정 지도로 해결할 문제를 정의하고 가설을 세웁니다." },
      { period: "3~4개월차", title: "UI 설계와 디자인 시스템", desc: "오토 레이아웃, 컴포넌트, 디자인 토큰으로 확장 가능한 디자인 시스템을 만듭니다." },
      { period: "5~6개월차", title: "개발 협업 팀 프로젝트", desc: "개발자·PM과 한 팀이 되어 핸드오프, 사용성 테스트, 출시 회고까지 경험합니다." },
    ],
    target: "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, Figma 등 디자인 도구를 다뤄 본 경험이 있는 예비 프로덕트 디자이너를 대상으로 합니다.",
    cohorts: [
      { id: 207, no: 7, status: "RECRUITING", funding: "국비지원", recruitStart: "2026.11.28", recruitEnd: "2026.12.22", startDate: "2027.01.18", endDate: "2027.07.09", capacity: 25, left: 5, price: 3_600_000, dday: 22 },
    ],
  },
  {
    slug: "pm-product-06",
    category: "PM",
    title: "IT 프로덕트 매니저 부트캠프",
    summary: "데이터 기반 가설 검증과 PRD 작성, 팀 프로젝트 리딩",
    lead: "시장과 사용자를 분석해 가설을 세우고, 데이터로 검증하며, 개발·디자인 팀을 이끄는 실무 PM 역량을 기르는 6개월 과정입니다.",
    highlights: [
      { label: "실습 중심 커리큘럼", value: "560시간" },
      { label: "현직 PM 멘토링", value: "주 1회" },
      { label: "직접 쓰는 PRD", value: "5건" },
    ],
    introBody:
      "기획서를 잘 쓰는 사람을 넘어, 지표로 문제를 정의하고 실험으로 답을 찾는 PM을 목표로 합니다. 마지막 두 달은 실제 팀을 리딩하며 출시까지 책임집니다.",
    tools: ["SQL", "GA4", "Amplitude", "Figma", "Notion", "Jira"],
    curriculum: [
      { period: "1~2개월차", title: "프로덕트 사고와 문제 정의", desc: "시장·경쟁·사용자 분석으로 기회를 찾고, 검증 가능한 가설과 북극성 지표를 세웁니다." },
      { period: "3~4개월차", title: "데이터 분석과 실험 설계", desc: "SQL로 데이터를 직접 뽑고, 퍼널 분석과 A/B 테스트를 설계·해석합니다." },
      { period: "5~6개월차", title: "PRD와 팀 프로젝트 리딩", desc: "PRD 작성, 로드맵 수립, 스프린트 운영으로 개발·디자인 팀과 서비스를 출시합니다." },
    ],
    target: "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, IT 서비스 기획이나 운영에 관심이 있는 예비 PM을 대상으로 합니다. 전공과 개발 경험은 묻지 않습니다.",
    cohorts: [
      { id: 306, no: 6, status: "RECRUITING", funding: "국비지원", recruitStart: "2026.11.24", recruitEnd: "2026.12.28", startDate: "2027.01.25", endDate: "2027.07.16", capacity: 25, left: 11, price: 3_400_000, dday: 28 },
    ],
  },
  {
    slug: "backend-node-04",
    category: "백엔드",
    title: "백엔드 Node.js & NestJS 실무 과정",
    summary: "TypeScript 기반 확장 가능한 API 서버와 실시간 이벤트 처리",
    lead: "TypeScript와 NestJS로 확장 가능한 API 서버를 설계하고, 메시지 큐와 WebSocket으로 실시간 이벤트를 처리하는 6개월 과정입니다.",
    highlights: [
      { label: "실습 중심 커리큘럼", value: "640시간" },
      { label: "시니어 PR 리뷰", value: "주 2회" },
      { label: "팀 파이널 프로젝트", value: "6주" },
    ],
    introBody:
      "하나의 언어(TypeScript)로 서버까지 다루며, 비동기 처리와 이벤트 기반 아키텍처를 깊이 있게 익혀 스타트업 실무에 바로 투입될 수 있는 백엔드 개발자로 성장합니다.",
    tools: ["TypeScript", "Node.js", "NestJS", "PostgreSQL", "Redis", "Kafka", "Docker"],
    curriculum: [
      { period: "1~2개월차", title: "TypeScript와 Node.js 런타임", desc: "비동기 처리, 이벤트 루프, 스트림을 이해하고 프레임워크 없이 HTTP 서버를 만들어 봅니다." },
      { period: "3~4개월차", title: "NestJS, DB 설계와 인증", desc: "모듈 구조, ORM과 트랜잭션, 세션·토큰 인증, 테스트 자동화를 학습합니다." },
      { period: "5~6개월차", title: "실시간 이벤트 팀 프로젝트", desc: "WebSocket과 메시지 큐로 실시간 서비스를 만들고, 컨테이너로 배포·운영합니다." },
    ],
    target: "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, JavaScript 기초 문법을 이해한 예비 백엔드 개발자를 대상으로 합니다.",
    cohorts: [
      { id: 404, no: 4, status: "UPCOMING", funding: "자비", recruitStart: "2027.01.05", recruitEnd: "2027.01.30", startDate: "2027.02.15", endDate: "2027.08.06", capacity: 30, left: 30, price: 3_900_000 },
    ],
  },
  {
    slug: "frontend-next-08",
    category: "프론트엔드",
    title: "Next.js 풀스택 트랙",
    summary: "서버 컴포넌트와 엣지 렌더링 기반 프로덕션 웹 애플리케이션 구축",
    lead: "Next.js의 서버 컴포넌트와 엣지 렌더링으로 화면부터 데이터 계층까지 혼자서도 서비스를 완성하는 풀스택 6개월 과정입니다.",
    highlights: [
      { label: "실습 중심 커리큘럼", value: "640시간" },
      { label: "시니어 코드 리뷰", value: "주 2회" },
      { label: "팀 파이널 프로젝트", value: "6주" },
    ],
    introBody:
      "렌더링 전략(SSR·SSG·스트리밍)을 상황에 맞게 고르고, 인증과 DB까지 직접 다루며 '혼자서도 출시할 수 있는' 프론트엔드 개발자를 목표로 합니다.",
    tools: ["TypeScript", "Next.js", "React", "Prisma", "PostgreSQL", "Vercel", "Playwright"],
    curriculum: [
      { period: "1~2개월차", title: "Next.js 앱 라우터와 서버 컴포넌트", desc: "라우팅, 레이아웃, 서버·클라이언트 컴포넌트의 경계와 데이터 패칭 전략을 익힙니다." },
      { period: "3~4개월차", title: "데이터 계층과 인증", desc: "Route Handler, ORM, 인증·권한, 캐싱 전략으로 풀스택 기능을 완성합니다." },
      { period: "5~6개월차", title: "엣지 렌더링과 프로덕션 배포", desc: "성능 측정과 최적화, 엣지 배포, 모니터링을 갖춘 서비스를 팀으로 출시합니다." },
    ],
    target: "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, React 기초를 경험해 본 예비 프론트엔드·풀스택 개발자를 대상으로 합니다.",
    cohorts: [
      { id: 508, no: 8, status: "CLOSED", funding: "자비", recruitStart: "2026.10.15", recruitEnd: "2026.11.15", startDate: "2026.12.01", endDate: "2027.05.21", capacity: 30, left: 0, price: 4_000_000 },
    ],
  },
];

export const findCourse = (slug: string | undefined) => COURSES.find((c) => c.slug === slug);

/** 메인 "지금 모집 중인 과정": 모집중 기수가 있는 과정을 마감이 가까운 순으로 */
export const recruitingCourses = () =>
  COURSES.flatMap((course) =>
    course.cohorts.filter((c) => c.status === "RECRUITING").map((cohort) => ({ course, cohort })),
  ).sort((a, b) => (a.cohort.dday ?? 0) - (b.cohort.dday ?? 0));

/** 과정 카드에 보여 줄 대표 기수: 모집중 → 모집예정 → 그 외(마감) 순으로 고른다 */
export const representativeCohort = (course: Course): Cohort =>
  course.cohorts.find((c) => c.status === "RECRUITING") ??
  course.cohorts.find((c) => c.status === "UPCOMING") ??
  course.cohorts[0];

/** 과정 목록 분야 탭 순서 */
export const CATEGORIES = ["백엔드", "프론트엔드", "UI/UX 디자인", "PM"];
