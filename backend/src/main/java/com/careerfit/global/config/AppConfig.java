package com.careerfit.global.config;

/**
 * 환경 변수에서 읽는 설정. 로컬에서는 환경 변수 없이 기본값으로 실행된다.
 *
 * @param port         서버 포트. Render 같은 배포 환경은 PORT 환경 변수로 포트를 알려준다.
 * @param cookieSecure 세션 쿠키에 Secure 속성을 붙일지 (HTTPS인 운영 환경에서 true)
 */
public record AppConfig(int port, boolean cookieSecure) {

    public static AppConfig fromEnv() {
        int port = Integer.parseInt(env("PORT", "8080"));
        boolean cookieSecure = Boolean.parseBoolean(env("COOKIE_SECURE", "false"));
        return new AppConfig(port, cookieSecure);
    }

    private static String env(String name, String defaultValue) {
        String value = System.getenv(name);
        return (value == null || value.isBlank()) ? defaultValue : value;
    }
}
