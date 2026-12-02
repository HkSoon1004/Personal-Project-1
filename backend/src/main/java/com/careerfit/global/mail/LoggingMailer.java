package com.careerfit.global.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 메일을 실제로 보내지 않고 로그에 남긴다 (M3). 어떤 메일이 언제 나가는지 서버 로그로 확인할 수 있다.
 * 받는 사람 이메일은 개인정보라 앞 두 글자만 보이게 가린다.
 */
public class LoggingMailer implements Mailer {

    private static final Logger log = LoggerFactory.getLogger(LoggingMailer.class);

    @Override
    public void send(String to, String subject, String body) {
        log.info("[메일 대신 로그] 받는 사람: {}, 제목: {}\n{}", mask(to), subject, body);
    }

    /** "user01@example.com" → "us****@example.com" */
    static String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 2) {
            return "**" + email.substring(Math.max(at, 0));
        }
        return email.substring(0, 2) + "*".repeat(at - 2) + email.substring(at);
    }
}
