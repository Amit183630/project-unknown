package com.platform.user.notification;

import com.platform.user.config.MailProperties;
import com.platform.user.otp.OtpPurpose;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Sends OTP emails asynchronously on Java 25 virtual threads with Spring Framework 7
 * native @Retryable (no legacy spring-retry dependency) and @ConcurrencyLimit.
 */
@Service
public class SmtpEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailSender.class);

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;
    private final MailProperties mailProperties;

    public SmtpEmailSender(
            JavaMailSender mailSender,
            SpringTemplateEngine templateEngine,
            MailProperties mailProperties
    ) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.mailProperties = mailProperties;
    }

    @Override
    @Async
    @ConcurrencyLimit(20)
    @Retryable(
            includes = {MailException.class, IllegalStateException.class},
            maxRetries = 3,
            delay = 500,
            multiplier = 2.0
    )
    public void sendOtpEmail(String toEmail, String displayName, String otpCode, OtpPurpose purpose, Duration ttl) {
        EmailCopy copy = copyFor(purpose, displayName);

        Context ctx = new Context();
        ctx.setVariable("subject", copy.subject());
        ctx.setVariable("heading", copy.heading());
        ctx.setVariable("message", copy.message());
        ctx.setVariable("otp", otpCode);
        ctx.setVariable("expiryMinutes", Math.max(1, ttl.toMinutes()));

        String html = templateEngine.process("email/otp-email", ctx);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(mailProperties.from());
            helper.setTo(toEmail);
            helper.setSubject(copy.subject());
            helper.setText(html, true);
            mailSender.send(message);
            log.info("Sent {} OTP email to {}", purpose, toEmail);
        } catch (MessagingException ex) {
            throw new IllegalStateException("Failed to build OTP email", ex);
        }
    }

    private EmailCopy copyFor(OtpPurpose purpose, String displayName) {
        String app = mailProperties.appName();
        return switch (purpose) {
            case EMAIL_VERIFICATION, PHONE_VERIFICATION -> new EmailCopy(
                    "Verify your " + app + " email",
                    "Welcome, " + displayName + "!",
                    "Enter the verification code below to confirm your email address and activate your account."
            );
            case LOGIN_MFA -> new EmailCopy(
                    "Your " + app + " sign-in code",
                    "Confirm your sign-in",
                    "Hi " + displayName + ", enter this one-time code to finish signing in to your account."
            );
            case PASSWORD_RESET -> new EmailCopy(
                    "Reset your " + app + " password",
                    "Password reset request",
                    "Hi " + displayName + ", use the code below to reset your password."
            );
        };
    }

    private record EmailCopy(String subject, String heading, String message) {
    }
}
