package com.careerfit;

import com.careerfit.application.controller.AdminApplicationController;
import com.careerfit.application.controller.ApplicationController;
import com.careerfit.application.repository.ApplicationRepository;
import com.careerfit.application.repository.InMemoryApplicationRepository;
import com.careerfit.application.service.AdminApplicationService;
import com.careerfit.application.service.ApplicationNotifier;
import com.careerfit.application.service.ApplicationService;
import com.careerfit.application.service.PaymentDeadlineService;
import com.careerfit.global.mail.LoggingMailer;
import com.careerfit.dashboard.controller.DashboardController;
import com.careerfit.dashboard.service.DashboardService;
import com.careerfit.global.lock.KeyedLocks;
import com.careerfit.global.mail.Mailer;
import com.careerfit.refund.controller.AdminPaymentController;
import com.careerfit.refund.controller.RefundController;
import com.careerfit.refund.service.AdminPaymentService;
import com.careerfit.refund.domain.RefundPolicy;
import com.careerfit.refund.repository.InMemoryRefundRepository;
import com.careerfit.refund.repository.RefundRepository;
import com.careerfit.refund.service.RefundService;
import com.careerfit.payment.controller.PaymentController;
import com.careerfit.payment.gateway.PaymentGateway;
import com.careerfit.payment.gateway.TossPaymentGateway;
import com.careerfit.payment.gateway.UnavailablePaymentGateway;
import com.careerfit.payment.repository.InMemoryPaymentRepository;
import com.careerfit.payment.repository.PaymentRepository;
import com.careerfit.payment.service.PaymentNotifier;
import com.careerfit.payment.service.PaymentService;
import com.careerfit.cohort.controller.AdminCohortController;
import com.careerfit.cohort.repository.CohortRepository;
import com.careerfit.cohort.repository.InMemoryCohortRepository;
import com.careerfit.cohort.service.AdminCohortService;
import com.careerfit.cohort.service.CohortCancellationService;
import com.careerfit.coupon.controller.AdminCouponController;
import com.careerfit.coupon.repository.CouponRepository;
import com.careerfit.coupon.repository.InMemoryCouponRepository;
import com.careerfit.coupon.service.CouponService;
import com.careerfit.course.controller.AdminCourseController;
import com.careerfit.course.controller.CourseController;
import com.careerfit.course.repository.CourseRepository;
import com.careerfit.course.repository.InMemoryCourseRepository;
import com.careerfit.course.service.AdminCourseService;
import com.careerfit.course.service.CourseService;
import com.careerfit.global.auth.BcryptPasswordHasher;
import com.careerfit.global.auth.InMemoryLoginSessionRepository;
import com.careerfit.global.auth.LoginSessionRepository;
import com.careerfit.global.auth.PasswordHasher;
import com.careerfit.global.auth.SessionCookies;
import com.careerfit.global.config.AppConfig;
import com.careerfit.global.http.Access;
import com.careerfit.global.http.ApiHttpHandler;
import com.careerfit.global.http.ApiServer;
import com.careerfit.global.http.Response;
import com.careerfit.global.http.Router;
import com.careerfit.global.json.ObjectMappers;
import com.careerfit.global.time.Clocks;
import com.careerfit.member.controller.AuthController;
import com.careerfit.member.controller.MemberController;
import com.careerfit.member.repository.InMemoryMemberRepository;
import com.careerfit.member.repository.MemberRepository;
import com.careerfit.member.service.AuthService;
import com.careerfit.member.service.MemberService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 시작점. 설정 읽기 → 객체 만들어 생성자로 연결 → 서버 시작.
 * Spring의 DI 컨테이너가 하던 "객체 연결"을 여기서 직접 한다.
 */
public final class Application {

    private static final Logger log = LoggerFactory.getLogger(Application.class);

    private Application() {
    }

    public static void main(String[] args) throws IOException {
        AppConfig config = AppConfig.fromEnv();
        ApiServer server = start(config, Clocks.seoul(), new BcryptPasswordHasher(BcryptPasswordHasher.DEFAULT_COST));
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        log.info("서버 시작: http://localhost:{}", server.port());
    }

    /** 테스트도 같은 연결 코드로 서버를 띄운다 (임의 포트, 고정된 시계, 빠른 해시). PG는 설정(키)에 따라 정한다. */
    public static ApiServer start(AppConfig config, Clock clock, PasswordHasher passwordHasher) throws IOException {
        return start(config, clock, passwordHasher, paymentGatewayFrom(config));
    }

    /** 결제 테스트는 가짜 PG를 넣어 서버를 띄운다. */
    public static ApiServer start(AppConfig config, Clock clock, PasswordHasher passwordHasher,
                                  PaymentGateway paymentGateway) throws IOException {
        ObjectMapper objectMapper = ObjectMappers.create();
        if (config.demoData()) {
            // 데모 결제(가짜 결제 키)는 토스를 부르지 않고 환불되게 한다.
            paymentGateway = new DemoPaymentGateway(paymentGateway);
        }

        // 저장소: DB를 붙이면 JDBC 구현으로 바꾼다.
        MemberRepository memberRepository = new InMemoryMemberRepository();
        LoginSessionRepository sessionRepository = new InMemoryLoginSessionRepository();
        CourseRepository courseRepository = new InMemoryCourseRepository();
        CohortRepository cohortRepository = new InMemoryCohortRepository();
        ApplicationRepository applicationRepository = new InMemoryApplicationRepository();
        PaymentRepository paymentRepository = new InMemoryPaymentRepository();
        RefundRepository refundRepository = new InMemoryRefundRepository();
        CouponRepository couponRepository = new InMemoryCouponRepository();
        SampleData.SampleCohorts sampleCohorts = SampleData.load(courseRepository, cohortRepository);

        // 서비스
        MemberService memberService = new MemberService(memberRepository, passwordHasher, clock);
        AuthService authService = new AuthService(memberRepository, sessionRepository, passwordHasher, clock);
        CourseService courseService = new CourseService(courseRepository, cohortRepository);
        AdminCourseService adminCourseService = new AdminCourseService(courseRepository, cohortRepository);
        AdminCohortService adminCohortService = new AdminCohortService(cohortRepository, courseRepository);
        ApplicationService applicationService =
                new ApplicationService(applicationRepository, cohortRepository, courseRepository, clock);
        // 메일: 실제 발송은 보류 중이다 (CLAUDE.md M4). 지금은 보낼 내용을 로그에 남긴다.
        Mailer mailer = new LoggingMailer();
        ApplicationNotifier applicationNotifier = new ApplicationNotifier(mailer);
        AdminApplicationService adminApplicationService = new AdminApplicationService(applicationRepository,
                cohortRepository, courseRepository, memberRepository, applicationNotifier, clock);
        // 같은 지원서의 결제·환불이 동시에 실행되지 않게 결제와 환불이 같은 잠금을 쓴다.
        KeyedLocks applicationLocks = new KeyedLocks();
        CouponService couponService = new CouponService(couponRepository, clock);
        PaymentNotifier paymentNotifier = new PaymentNotifier(mailer);
        PaymentService paymentService = new PaymentService(paymentRepository, applicationRepository,
                cohortRepository, courseRepository, memberRepository, paymentGateway,
                paymentNotifier, couponService, applicationLocks, clock);
        RefundService refundService = new RefundService(paymentRepository, refundRepository, applicationRepository,
                cohortRepository, courseRepository, memberRepository, paymentGateway, paymentNotifier,
                new RefundPolicy(), couponService, applicationLocks, clock);
        AdminPaymentService adminPaymentService = new AdminPaymentService(paymentRepository, refundRepository,
                applicationRepository, cohortRepository, courseRepository, memberRepository);
        DashboardService dashboardService = new DashboardService(cohortRepository, courseRepository,
                applicationRepository, refundRepository, adminPaymentService, clock);
        PaymentDeadlineService paymentDeadlineService = new PaymentDeadlineService(applicationRepository,
                paymentRepository, cohortRepository, courseRepository, memberRepository, applicationNotifier, clock);
        CohortCancellationService cohortCancellationService = new CohortCancellationService(cohortRepository,
                courseRepository, applicationRepository, paymentRepository, memberRepository, refundService,
                applicationNotifier, clock);
        createAdmin(config, memberService);
        if (config.demoData()) {
            DemoData.load(sampleCohorts, memberRepository, applicationRepository, paymentRepository,
                    refundRepository, cohortRepository, couponRepository, passwordHasher, clock);
            log.info("시연용 데이터 생성: 공개 데모 계정 {}, 데모 회원 6명", DemoData.DEMO_LOGIN_ID);
        }

        // 컨트롤러 → 경로 등록
        Router router = new Router();
        // 배포 환경(Render)이 서버가 살아 있는지 확인하는 주소
        router.get("/api/health", Access.PUBLIC, request -> Response.ok(Map.of("status", "ok")));
        new AuthController(memberService, authService, new SessionCookies(config.cookieSecure())).registerRoutes(router);
        new MemberController(memberService).registerRoutes(router);
        new CourseController(courseService).registerRoutes(router);
        new AdminCourseController(adminCourseService).registerRoutes(router);
        new AdminCohortController(adminCohortService).registerRoutes(router);
        new ApplicationController(applicationService).registerRoutes(router);
        new AdminApplicationController(adminApplicationService).registerRoutes(router);
        new PaymentController(paymentService).registerRoutes(router);
        new RefundController(refundService).registerRoutes(router);
        new AdminPaymentController(adminPaymentService, refundService).registerRoutes(router);
        new DashboardController(dashboardService).registerRoutes(router);
        new AdminCouponController(couponService).registerRoutes(router);

        ApiServer server = new ApiServer(config.port(), new ApiHttpHandler(router, authService, objectMapper));
        scheduleExpiredSessionCleanup(server, authService);
        schedulePaymentDeadlines(server, paymentService, paymentDeadlineService, cohortCancellationService,
                refundService);
        server.start();
        return server;
    }

    /** TOSS_SECRET_KEY가 있으면 토스페이먼츠, 없으면 항상 실패하는 PG를 쓴다. 키는 로그에 남기지 않는다. */
    private static PaymentGateway paymentGatewayFrom(AppConfig config) {
        if (config.tossSecretKey() == null) {
            log.warn("TOSS_SECRET_KEY가 없어 결제 승인을 할 수 없음");
            return new UnavailablePaymentGateway();
        }
        return new TossPaymentGateway(config.tossSecretKey(), TossPaymentGateway.DEFAULT_BASE_URI,
                ObjectMappers.create());
    }

    /** 환경 변수(ADMIN_LOGIN_ID, ADMIN_PASSWORD)가 있으면 관리자 계정을 만든다. 비밀번호는 로그에 남기지 않는다. */
    private static void createAdmin(AppConfig config, MemberService memberService) {
        if (config.admin() == null) {
            log.info("관리자 환경 변수가 없어 관리자 계정을 만들지 않음");
            return;
        }
        boolean created = memberService.createAdminIfAbsent(config.admin().loginId(), config.admin().password());
        log.info(created ? "관리자 계정 생성: {}" : "관리자 계정이 이미 있음: {}", config.admin().loginId());
    }

    /**
     * 결제 시간 관리를 1분마다 한다 (FR-PAY-08, 09, FR-NTF-01, FR-EXT-04, FR-RFD-05).
     * ① 선점 10분이 지난 결제의 자리 반환 ② 결제 기한이 지난 합격 지원서 만료 ③ 기한 24시간 전 안내 메일
     * ④ 모집 마감 후 인원이 모자란 기수 폐강·전액 환불 ⑤ 실패한 환불 다시 시도 (실패 후 5분, 최대 3번)
     * 서버가 잠들었다 깨어나면(Render 무료 요금제) 시작 5초 뒤 첫 실행에서 밀린 일을 한꺼번에 처리한다.
     * 결제 준비 요청도 자리가 없으면 만료된 선점을 먼저 정리하므로 스케줄러를 기다리지 않는다.
     */
    private static void schedulePaymentDeadlines(ApiServer server, PaymentService paymentService,
                                                 PaymentDeadlineService paymentDeadlineService,
                                                 CohortCancellationService cohortCancellationService,
                                                 RefundService refundService) {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleWithFixedDelay(() -> {
            try {
                int reservations = paymentService.expireReservations();
                int applications = paymentDeadlineService.expireOverdueApplications();
                int reminders = paymentDeadlineService.sendPaymentReminders();
                // 선점 만료를 먼저 정리한 뒤에 폐강을 판단한다 (만료된 선점이 확정 인원 계산에 끼지 않게).
                int canceledCohorts = cohortCancellationService.cancelUnderfilledCohorts();
                int retriedRefunds = refundService.retryFailedRefunds();
                if (reservations + applications + reminders + canceledCohorts + retriedRefunds > 0) {
                    log.info("결제 시간 관리: 선점 만료 {}건, 지원서 기한 만료 {}건, 기한 안내 메일 {}건, 폐강 {}건, 환불 재시도 {}건",
                            reservations, applications, reminders, canceledCohorts, retriedRefunds);
                }
            } catch (Exception e) {
                // 예외가 밖으로 나가면 이후 실행이 모두 멈추므로 여기서 잡는다.
                log.error("결제 시간 관리 실패", e);
            }
        }, 5, 60, TimeUnit.SECONDS);
        server.onStop(scheduler::shutdownNow);
    }

    /** 만료된 세션을 1시간마다 지운다. */
    private static void scheduleExpiredSessionCleanup(ApiServer server, AuthService authService) {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleAtFixedRate(() -> {
            try {
                int deleted = authService.deleteExpiredSessions();
                if (deleted > 0) {
                    log.info("만료 세션 {}개 삭제", deleted);
                }
            } catch (Exception e) {
                // 예외가 밖으로 나가면 이후 실행이 모두 멈추므로 여기서 잡는다.
                log.error("만료 세션 정리 실패", e);
            }
        }, 1, 1, TimeUnit.HOURS);
        server.onStop(scheduler::shutdownNow);
    }
}
