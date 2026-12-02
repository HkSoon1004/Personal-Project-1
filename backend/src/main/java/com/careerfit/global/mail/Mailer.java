package com.careerfit.global.mail;

/**
 * 메일 보내기. 지금은 로그로 남기는 구현(LoggingMailer)만 있고, M4에서 실제 메일 서비스 구현을 추가한다.
 * 실제 구현은 외부 API 키가 필요하므로 키는 환경 변수로 받는다 (저장소에 넣지 않는다).
 */
public interface Mailer {

    /**
     * @param to      받는 사람 이메일
     * @param subject 제목
     * @param body    본문 (일반 텍스트)
     */
    void send(String to, String subject, String body);
}
