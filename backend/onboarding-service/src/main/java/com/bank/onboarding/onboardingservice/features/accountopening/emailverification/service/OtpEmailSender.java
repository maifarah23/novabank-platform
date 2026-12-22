package com.bank.onboarding.onboardingservice.features.accountopening.emailverification.service;

import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config.MailSenderProperties;
import com.bank.onboarding.onboardingservice.shared.exception.BusinessException;
import com.bank.onboarding.onboardingservice.shared.exception.ErrorCode;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Slf4j
@Component
@RequiredArgsConstructor
public class OtpEmailSender {

    private  static final String SUBJECT ="Your NovaBank verification code";

    private final JavaMailSender  mailSender;
    private final MailSenderProperties mailSenderProperties;

    public void sendOtp(String toEmail, String firstName, String code, Duration validFor){
        long minutes = validFor.toMinutes();
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper =
                    new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());

            helper.setFrom(mailSenderProperties.from(), mailSenderProperties.fromName());
            helper.setTo(toEmail);
            helper.setSubject(SUBJECT);
            helper.setText(plainText(firstName , code , minutes) , html(firstName , code , minutes));

            mailSender.send(message);
            log.info("OTP email sent to {}", maskEmail(toEmail));


        }catch (MailException | MessagingException | UnsupportedEncodingException e) {
            log.error("Failed to send OTP email to {}", maskEmail(toEmail), e);
            throw new BusinessException(ErrorCode.EMAIL_SEND_FAILED);
        }
    }

    private String plainText(String firstName, String code, long minutes){
        return """
                Hello %s,

                Your NovaBank verification code is: %s

                It expires in %d minutes.
                If you did not request this code, you can ignore this email.

                NovaBank will never ask you to share this code.
                """.formatted(firstName,code,minutes);
    }

    private String html(String firstName, String code, long minutes){
        String safeName = HtmlUtils.htmlEscape(firstName);

        return """
                <div style="font-family:Arial,sans-serif;max-width:480px;margin:auto;color:#0B1F44">
                  <h2 style="margin:0 0 4px">NOVA<span style="color:#F97316">BANK</span></h2>
                  <p>Hello %s,</p>
                  <p>Your verification code is:</p>
                  <p style="font-size:32px;font-weight:bold;letter-spacing:8px;margin:16px 0">%s</p>
                  <p>It expires in <b>%d minutes</b>.</p>
                  <p style="color:#6B7280;font-size:13px">
                    If you did not request this code, you can ignore this email.<br>
                    NovaBank will never ask you to share this code.
                  </p>
                </div>
                """.formatted(safeName, code, minutes);

    }

    private String maskEmail(String email){
        int at = email.indexOf("@");
        if (at <= 1){
            return  "***" + email.substring(Math.max(at, 0));
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

}
