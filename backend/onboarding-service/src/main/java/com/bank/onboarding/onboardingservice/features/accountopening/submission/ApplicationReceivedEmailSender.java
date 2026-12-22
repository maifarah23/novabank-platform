package com.bank.onboarding.onboardingservice.features.accountopening.submission;

import com.bank.onboarding.onboardingservice.features.accountopening.config.FrontendProperties;
import com.bank.onboarding.onboardingservice.features.accountopening.emailverification.config.MailSenderProperties;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
@RequiredArgsConstructor
public class ApplicationReceivedEmailSender {
    private static final String SUBJECT = "We received your NovaBank application";

    private final JavaMailSender mailSender;
    private final MailSenderProperties mailSenderProperties;
    private final FrontendProperties frontendProperties;

    // Runs only AFTER the submit is committed. A mail failure must never undo the submit

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onApplicationSubmitted(ApplicationSubmittedEvent event){
        String trackingLink = frontendProperties.statusUrl() + "?ref=" + event.applicationRef();
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper =
                    new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());

            helper.setFrom(mailSenderProperties.from(), mailSenderProperties.fromName());
            helper.setTo(event.email());
            helper.setSubject(SUBJECT);
            helper.setText(
                    plainText(event.firstName(), event.applicationRef(), trackingLink),
                    html(event.firstName(), event.applicationRef(), trackingLink));
            mailSender.send(message);
            log.info("Application received email sent for {}", event.applicationRef());
        }catch (Exception e) {
            // Logged only: the user already has the number on screen
            log.error("Failed to send application received email for {}", event.applicationRef(), e);
        }
    }

    private String plainText(String firstName, String applicationRef, String trackingLink) {
        return """
                Hello %s,

                Thank you. We received your NovaBank account application.

                Your application number is: %s

                Our team will review it and we will email you with the result.
                Track your application at: %s
                (you will need your application number and this email address)

                NovaBank will never ask you for your password or verification codes.
                """.formatted(firstName, applicationRef, trackingLink);
    }

    private String html(String firstName, String applicationRef, String trackingLink) {
        String safeName = HtmlUtils.htmlEscape(firstName);
        String safeLink = HtmlUtils.htmlEscape(trackingLink);

        return """
                <div style="font-family:Arial,sans-serif;max-width:480px;margin:auto;color:#0B1F44">
                  <h2 style="margin:0 0 4px">NOVA<span style="color:#F97316">BANK</span></h2>
                  <p>Hello %s,</p>
                  <p>Thank you. We received your account application.</p>
                  <p>Your application number is:</p>
                  <p style="font-size:26px;font-weight:bold;letter-spacing:2px;margin:16px 0">%s</p>
                  <p>Our team will review it and we will email you with the result.</p>
                  <p>
                    <a href="%s" style="background:#F97316;color:#fff;padding:10px 18px;
                       border-radius:6px;text-decoration:none;display:inline-block">Track my application</a>
                  </p>
                  <p style="color:#6B7280;font-size:13px">
                    You will need your application number and this email address.<br>
                    NovaBank will never ask you for your password or verification codes.
                  </p>
                </div>
                """.formatted(safeName, applicationRef, safeLink);
    }
}