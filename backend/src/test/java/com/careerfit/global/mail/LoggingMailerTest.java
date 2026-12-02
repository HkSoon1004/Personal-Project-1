package com.careerfit.global.mail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LoggingMailerTest {

    @Test
    void 로그에_남기는_이메일은_앞_두_글자만_보인다() {
        assertThat(LoggingMailer.mask("user01@example.com")).isEqualTo("us****@example.com");
        assertThat(LoggingMailer.mask("ab@example.com")).isEqualTo("**@example.com");
        assertThat(LoggingMailer.mask("a@example.com")).isEqualTo("**@example.com");
    }
}
