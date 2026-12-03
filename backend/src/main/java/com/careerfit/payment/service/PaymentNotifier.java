package com.careerfit.payment.service;

import com.careerfit.global.mail.Mailer;
import com.careerfit.member.domain.Member;
import com.careerfit.payment.domain.Payment;
import java.text.NumberFormat;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 결제 안내 메일 (FR-PAY-05, FR-NTF-01). 메일이 실패해도 결제는 이미 끝났으므로 예외를 던지지 않고 로그만 남긴다.
 */
public class PaymentNotifier {

    private static final Logger log = LoggerFactory.getLogger(PaymentNotifier.class);

    private final Mailer mailer;

    public PaymentNotifier(Mailer mailer) {
        this.mailer = mailer;
    }

    /** 결제 완료·수강 확정 안내 */
    public void notifyConfirmed(Member member, Payment payment, String orderName) {
        String subject = "[커리어핏] " + orderName + " 결제 완료·수강 확정 안내";
        String body = member.getName() + "님, " + orderName + " 결제가 완료되어 수강이 확정되었습니다.\n"
                + "결제 금액: " + NumberFormat.getNumberInstance(Locale.KOREA).format(payment.getAmount()) + "원\n"
                + "주문 번호: " + payment.getOrderId() + "\n"
                + "결제·환불 내역은 마이페이지에서 확인할 수 있습니다.";
        try {
            mailer.send(member.getEmail(), subject, body);
        } catch (Exception e) {
            log.error("결제 안내 메일 발송 실패 (회원 id {}): {}", member.getId(), subject, e);
        }
    }
}
