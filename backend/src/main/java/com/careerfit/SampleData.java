package com.careerfit;

import com.careerfit.cohort.domain.Cohort;
import com.careerfit.cohort.domain.CohortStatus;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.course.domain.Course;
import com.careerfit.course.domain.CourseCategory;
import com.careerfit.course.domain.CurriculumItem;
import com.careerfit.course.domain.Highlight;
import com.careerfit.course.repository.CourseRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * 서버가 뜰 때 메모리 저장소에 넣는 시작 데이터 (Stitch 시안의 예시 과정 6개).
 * 메모리 저장소는 재시작하면 비므로, 배포 환경에서도 화면에 보일 데이터가 있도록 매번 넣는다.
 * DB를 붙이면 이 클래스는 지우고 관리자 화면으로 등록한 데이터를 쓴다.
 */
final class SampleData {

    private SampleData() {
    }

    /** 시연용 데이터(DemoData)가 지원서를 넣을 기수들의 id */
    record SampleCohorts(long backend12, long frontend9, long design7, long pm6, long next8, long pmCourse) {
    }

    static SampleCohorts load(CourseRepository courseRepository, CohortRepository cohortRepository) {
        long backend = courseRepository.save(Course.register(
                "백엔드 자바 스프링 부트캠프",
                CourseCategory.BACKEND,
                "대용량 트래픽 처리와 MSA 설계까지 실무 아키텍처 완성",
                "Java, Spring Boot, JPA를 기반으로 대용량 트래픽 처리와 MSA 설계까지 현업 시니어 코드 리뷰로 완성하는 6개월 집중 과정입니다.",
                "단순 CRUD 구현을 넘어 동시성 제어, 인덱스 튜닝, 분산 락, CI/CD 파이프라인 구축까지 실무에서 마주하는 문제를 직접 해결하며 성장합니다.",
                List.of(new Highlight("실습 중심 커리큘럼", "640시간"), new Highlight("시니어 PR 리뷰", "주 2회"),
                        new Highlight("팀 파이널 프로젝트", "6주")),
                List.of("Java 21", "Spring Boot", "JPA", "MySQL", "Redis", "Docker", "AWS"),
                List.of(
                        new CurriculumItem("1~2개월차", "Java 핵심과 객체지향 설계",
                                "컬렉션 프레임워크, 제네릭, 함수형 프로그래밍 및 JUnit5 기반 TDD 실전 훈련을 진행합니다."),
                        new CurriculumItem("3~4개월차", "Spring Boot, JPA & DB 튜닝",
                                "트랜잭션 격리 수준, N+1 문제 해결, Redis 캐싱 및 대용량 쿼리 최적화를 학습합니다."),
                        new CurriculumItem("5~6개월차", "실무 팀 프로젝트 및 배포",
                                "프론트엔드·디자이너와 협업하여 실제 커머스 서비스를 설계·배포하고 부하 테스트를 수행합니다.")),
                "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, 기초 프로그래밍 문법을 이해한 예비 백엔드 개발자를 대상으로 합니다.",
                List.of(), true)).getId();
        long backend12 = cohortRepository.save(cohort(backend, 12, "2026-11-20", "2026-12-15", "2027-01-04", "2027-06-25",
                30, 4_200_000, CohortStatus.RECRUITING, 22, 3_780_000L, "2026-12-13")).getId();
        cohortRepository.save(cohort(backend, 13, "2027-01-25", "2027-02-19", "2027-03-02", "2027-08-20",
                30, 4_200_000, CohortStatus.SCHEDULED, 0, 3_780_000L, "2027-02-05"));

        long frontend = courseRepository.save(Course.register(
                "프론트엔드 React & TS 부트캠프",
                CourseCategory.FRONTEND,
                "성능 최적화와 디자인 시스템 구축 중심의 웹 엔지니어링",
                "TypeScript와 React로 상태 관리, 렌더링 성능 최적화, 디자인 시스템 구축까지 실무 프론트엔드 엔지니어링을 익히는 6개월 과정입니다.",
                "화면을 '그리는' 수준을 넘어 브라우저 렌더링 원리를 이해하고, 측정 가능한 성능 개선과 재사용 가능한 컴포넌트 설계로 팀의 생산성을 높이는 개발자로 성장합니다.",
                List.of(new Highlight("실습 중심 커리큘럼", "640시간"), new Highlight("시니어 코드 리뷰", "주 2회"),
                        new Highlight("팀 파이널 프로젝트", "6주")),
                List.of("TypeScript", "React", "TanStack Query", "Vite", "Tailwind CSS", "Storybook", "Playwright"),
                List.of(
                        new CurriculumItem("1~2개월차", "JavaScript·TypeScript와 브라우저 원리",
                                "이벤트 루프, 렌더링 파이프라인, 타입 설계를 익히고 바닐라 JS로 SPA를 직접 만들어 봅니다."),
                        new CurriculumItem("3~4개월차", "React 심화와 성능 최적화",
                                "서버 상태 관리, 렌더링 최적화, Core Web Vitals 측정과 개선을 실습합니다."),
                        new CurriculumItem("5~6개월차", "디자인 시스템과 팀 프로젝트 배포",
                                "디자이너와 함께 컴포넌트 라이브러리를 만들고, 테스트와 CI/CD를 갖춘 서비스를 배포합니다.")),
                "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, HTML·CSS·JavaScript 기초 문법을 익힌 예비 프론트엔드 개발자를 대상으로 합니다.",
                List.of(), true)).getId();
        long frontend9 = cohortRepository.save(cohort(frontend, 9, "2026-11-25", "2026-12-20", "2027-01-11", "2027-07-02",
                30, 3_800_000, CohortStatus.RECRUITING, 18)).getId();

        long design = courseRepository.save(Course.register(
                "프로덕트 UI/UX 디자인 부트캠프",
                CourseCategory.DESIGN,
                "문제 정의부터 디자인 시스템, 개발 협업까지 실전 포트폴리오",
                "사용자 리서치로 문제를 정의하고, 디자인 시스템과 개발 협업까지 경험하며 실무형 포트폴리오를 완성하는 6개월 과정입니다.",
                "예쁜 화면보다 '왜 이 화면인가'를 설명할 수 있는 디자이너를 목표로 합니다. 리서치 근거, 설계 의도, 개발 핸드오프까지 포트폴리오에 그대로 담습니다.",
                List.of(new Highlight("실습 중심 커리큘럼", "600시간"), new Highlight("현직 디자이너 크리틱", "주 1회"),
                        new Highlight("완성 포트폴리오", "3개")),
                List.of("Figma", "FigJam", "디자인 토큰", "Maze", "Notion", "Jira"),
                List.of(
                        new CurriculumItem("1~2개월차", "UX 리서치와 문제 정의",
                                "사용자 인터뷰, 페르소나, 고객 여정 지도로 해결할 문제를 정의하고 가설을 세웁니다."),
                        new CurriculumItem("3~4개월차", "UI 설계와 디자인 시스템",
                                "오토 레이아웃, 컴포넌트, 디자인 토큰으로 확장 가능한 디자인 시스템을 만듭니다."),
                        new CurriculumItem("5~6개월차", "개발 협업 팀 프로젝트",
                                "개발자·PM과 한 팀이 되어 핸드오프, 사용성 테스트, 출시 회고까지 경험합니다.")),
                "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, Figma 등 디자인 도구를 다뤄 본 경험이 있는 예비 프로덕트 디자이너를 대상으로 합니다.",
                List.of(), true)).getId();
        long design7 = cohortRepository.save(cohort(design, 7, "2026-11-28", "2026-12-22", "2027-01-18", "2027-07-09",
                25, 3_600_000, CohortStatus.RECRUITING, 20)).getId();

        long pm = courseRepository.save(Course.register(
                "IT 프로덕트 매니저 부트캠프",
                CourseCategory.PM,
                "데이터 기반 가설 검증과 PRD 작성, 팀 프로젝트 리딩",
                "시장과 사용자를 분석해 가설을 세우고, 데이터로 검증하며, 개발·디자인 팀을 이끄는 실무 PM 역량을 기르는 6개월 과정입니다.",
                "기획서를 잘 쓰는 사람을 넘어, 지표로 문제를 정의하고 실험으로 답을 찾는 PM을 목표로 합니다. 마지막 두 달은 실제 팀을 리딩하며 출시까지 책임집니다.",
                List.of(new Highlight("실습 중심 커리큘럼", "560시간"), new Highlight("현직 PM 멘토링", "주 1회"),
                        new Highlight("직접 쓰는 PRD", "5건")),
                List.of("SQL", "GA4", "Amplitude", "Figma", "Notion", "Jira"),
                List.of(
                        new CurriculumItem("1~2개월차", "프로덕트 사고와 문제 정의",
                                "시장·경쟁·사용자 분석으로 기회를 찾고, 검증 가능한 가설과 북극성 지표를 세웁니다."),
                        new CurriculumItem("3~4개월차", "데이터 분석과 실험 설계",
                                "SQL로 데이터를 직접 뽑고, 퍼널 분석과 A/B 테스트를 설계·해석합니다."),
                        new CurriculumItem("5~6개월차", "PRD와 팀 프로젝트 리딩",
                                "PRD 작성, 로드맵 수립, 스프린트 운영으로 개발·디자인 팀과 서비스를 출시합니다.")),
                "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, IT 서비스 기획이나 운영에 관심이 있는 예비 PM을 대상으로 합니다. 전공과 개발 경험은 묻지 않습니다.",
                List.of(), true)).getId();
        long pm6 = cohortRepository.save(cohort(pm, 6, "2026-11-24", "2026-12-28", "2027-01-25", "2027-07-16",
                25, 3_400_000, CohortStatus.RECRUITING, 14)).getId();

        long node = courseRepository.save(Course.register(
                "백엔드 Node.js & NestJS 실무 과정",
                CourseCategory.BACKEND,
                "TypeScript 기반 확장 가능한 API 서버와 실시간 이벤트 처리",
                "TypeScript와 NestJS로 확장 가능한 API 서버를 설계하고, 메시지 큐와 WebSocket으로 실시간 이벤트를 처리하는 6개월 과정입니다.",
                "하나의 언어(TypeScript)로 서버까지 다루며, 비동기 처리와 이벤트 기반 아키텍처를 깊이 있게 익혀 스타트업 실무에 바로 투입될 수 있는 백엔드 개발자로 성장합니다.",
                List.of(new Highlight("실습 중심 커리큘럼", "640시간"), new Highlight("시니어 PR 리뷰", "주 2회"),
                        new Highlight("팀 파이널 프로젝트", "6주")),
                List.of("TypeScript", "Node.js", "NestJS", "PostgreSQL", "Redis", "Kafka", "Docker"),
                List.of(
                        new CurriculumItem("1~2개월차", "TypeScript와 Node.js 런타임",
                                "비동기 처리, 이벤트 루프, 스트림을 이해하고 프레임워크 없이 HTTP 서버를 만들어 봅니다."),
                        new CurriculumItem("3~4개월차", "NestJS, DB 설계와 인증",
                                "모듈 구조, ORM과 트랜잭션, 세션·토큰 인증, 테스트 자동화를 학습합니다."),
                        new CurriculumItem("5~6개월차", "실시간 이벤트 팀 프로젝트",
                                "WebSocket과 메시지 큐로 실시간 서비스를 만들고, 컨테이너로 배포·운영합니다.")),
                "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, JavaScript 기초 문법을 이해한 예비 백엔드 개발자를 대상으로 합니다.",
                List.of(), true)).getId();
        cohortRepository.save(cohort(node, 4, "2027-01-05", "2027-01-30", "2027-02-15", "2027-08-06",
                30, 3_900_000, CohortStatus.SCHEDULED, 0));

        long next = courseRepository.save(Course.register(
                "Next.js 풀스택 트랙",
                CourseCategory.FRONTEND,
                "서버 컴포넌트와 엣지 렌더링 기반 프로덕션 웹 애플리케이션 구축",
                "Next.js의 서버 컴포넌트와 엣지 렌더링으로 화면부터 데이터 계층까지 혼자서도 서비스를 완성하는 풀스택 6개월 과정입니다.",
                "렌더링 전략(SSR·SSG·스트리밍)을 상황에 맞게 고르고, 인증과 DB까지 직접 다루며 '혼자서도 출시할 수 있는' 프론트엔드 개발자를 목표로 합니다.",
                List.of(new Highlight("실습 중심 커리큘럼", "640시간"), new Highlight("시니어 코드 리뷰", "주 2회"),
                        new Highlight("팀 파이널 프로젝트", "6주")),
                List.of("TypeScript", "Next.js", "React", "Prisma", "PostgreSQL", "Vercel", "Playwright"),
                List.of(
                        new CurriculumItem("1~2개월차", "Next.js 앱 라우터와 서버 컴포넌트",
                                "라우팅, 레이아웃, 서버·클라이언트 컴포넌트의 경계와 데이터 패칭 전략을 익힙니다."),
                        new CurriculumItem("3~4개월차", "데이터 계층과 인증",
                                "Route Handler, ORM, 인증·권한, 캐싱 전략으로 풀스택 기능을 완성합니다."),
                        new CurriculumItem("5~6개월차", "엣지 렌더링과 프로덕션 배포",
                                "성능 측정과 최적화, 엣지 배포, 모니터링을 갖춘 서비스를 팀으로 출시합니다.")),
                "평일 09:00 ~ 19:00 풀타임 몰입이 가능하고, React 기초를 경험해 본 예비 프론트엔드·풀스택 개발자를 대상으로 합니다.",
                List.of(), true)).getId();
        long next8 = cohortRepository.save(cohort(next, 8, "2026-10-15", "2026-11-15", "2026-12-01", "2027-05-21",
                30, 4_000_000, CohortStatus.CLOSED, 30)).getId();
        return new SampleCohorts(backend12, frontend9, design7, pm6, next8, pm);
    }

    private static Cohort cohort(long courseId, int generation, String recruitStart, String recruitEnd,
                                 String startDate, String endDate, int capacity, long price,
                                 CohortStatus status, int reservedCount) {
        return cohort(courseId, generation, recruitStart, recruitEnd, startDate, endDate, capacity, price, status,
                reservedCount, null, null);
    }

    /**
     * 모집은 시작일 00:00부터 마감일 23:59:59까지. 최소 개강 인원은 정원의 1/3로 둔다.
     * 얼리버드(FR-EXT-02)는 earlyBirdEnd 날짜 23:59:59까지. 얼리버드가 없으면 둘 다 null
     */
    private static Cohort cohort(long courseId, int generation, String recruitStart, String recruitEnd,
                                 String startDate, String endDate, int capacity, long price,
                                 CohortStatus status, int reservedCount, Long earlyBirdPrice, String earlyBirdEnd) {
        return Cohort.register(courseId, generation,
                        LocalDate.parse(recruitStart).atStartOfDay(),
                        LocalDateTime.of(LocalDate.parse(recruitEnd), LocalTime.of(23, 59, 59)),
                        LocalDate.parse(startDate), LocalDate.parse(endDate),
                        capacity, capacity / 3, price, earlyBirdPrice,
                        earlyBirdEnd == null ? null : LocalDateTime.of(LocalDate.parse(earlyBirdEnd), LocalTime.of(23, 59, 59)))
                .withSampleState(status, reservedCount);
    }
}
