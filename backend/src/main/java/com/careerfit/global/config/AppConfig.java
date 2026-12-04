package com.careerfit.global.config;

/**
 * 환경 변수에서 읽는 설정. 로컬에서는 환경 변수 없이 기본값으로 실행된다.
 * 비밀 값(관리자 비밀번호 등)은 코드에 쓰지 않고 환경 변수로만 받는다.
 * 로컬은 저장소 루트의 .env(커밋하지 않음)를 ./gradlew run이 읽어 넘기고, Render는 대시보드의 Environment에 넣는다.
 *
 * @param port         서버 포트. Render 같은 배포 환경은 PORT 환경 변수로 포트를 알려준다.
 * @param cookieSecure 세션 쿠키에 Secure 속성을 붙일지 (HTTPS인 운영 환경에서 true)
 * @param admin          서버 시작 시 만들 관리자 계정. 환경 변수가 없으면 null이고 관리자를 만들지 않는다.
 * @param tossSecretKey  토스페이먼츠 시크릿 키 (TOSS_SECRET_KEY). 없으면 null이고 결제 승인이 항상 실패한다.
 * @param demoData       서버가 뜰 때 시연용 회원·지원서·결제를 넣을지 (DEMO_DATA, 기본 true). 테스트는 false
 */
public record AppConfig(int port, boolean cookieSecure, AdminAccount admin, String tossSecretKey, boolean demoData) {

    /** 관리자 계정 없이 실행하는 설정 (테스트용) */
    public AppConfig(int port, boolean cookieSecure) {
        this(port, cookieSecure, null, null, false);
    }

    /** PG 키 없이 실행하는 설정 (테스트용. 테스트는 가짜 PG를 쓴다) */
    public AppConfig(int port, boolean cookieSecure, AdminAccount admin) {
        this(port, cookieSecure, admin, null, false);
    }

    /** toString에 시크릿 키가 찍혀 로그로 새지 않게 가린다. */
    @Override
    public String toString() {
        return "AppConfig[port=" + port + ", cookieSecure=" + cookieSecure + ", admin=" + (admin != null)
                + ", tossSecretKey=" + (tossSecretKey != null ? "(설정됨)" : "(없음)") + ", demoData=" + demoData + "]";
    }

    public static AppConfig fromEnv() {
        int port = Integer.parseInt(env("PORT", "8080"));
        boolean cookieSecure = Boolean.parseBoolean(env("COOKIE_SECURE", "false"));
        boolean demoData = Boolean.parseBoolean(env("DEMO_DATA", "true"));
        return new AppConfig(port, cookieSecure, adminFromEnv(), env("TOSS_SECRET_KEY", null), demoData);
    }

    private static AdminAccount adminFromEnv() {
        String loginId = env("ADMIN_LOGIN_ID", null);
        String password = env("ADMIN_PASSWORD", null);
        if (loginId == null && password == null) {
            return null;
        }
        // 둘 중 하나만 있으면 설정 실수다. 조용히 넘어가지 않고 서버 시작을 멈춘다.
        if (loginId == null || password == null) {
            throw new IllegalStateException("ADMIN_LOGIN_ID와 ADMIN_PASSWORD는 함께 설정해야 합니다.");
        }
        return new AdminAccount(loginId, password);
    }

    private static String env(String name, String defaultValue) {
        String value = System.getenv(name);
        return (value == null || value.isBlank()) ? defaultValue : value;
    }
}
