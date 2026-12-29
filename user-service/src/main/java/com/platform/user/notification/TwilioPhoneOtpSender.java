package com.platform.user.notification;

import com.platform.user.config.MessagingProperties;
import com.platform.user.otp.OtpChannel;
import com.platform.user.otp.OtpPurpose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.Executors;

/**
 * Production WhatsApp & SMS adapter powered by Twilio Messages REST API.
 * Uses Java 25 virtual threads + Spring Framework 7 native @Retryable (no bloated SDK dependency).
 */
@Service
@ConditionalOnProperty(name = "app.messaging.provider", havingValue = "twilio")
public class TwilioPhoneOtpSender implements PhoneOtpSender {

    private static final Logger log = LoggerFactory.getLogger(TwilioPhoneOtpSender.class);

    private final MessagingProperties props;
    private final RestClient restClient;

    public TwilioPhoneOtpSender(MessagingProperties props) {
        this.props = props;
        HttpClient jdkClient = HttpClient.newBuilder()
                .executor(Executors.newVirtualThreadPerTaskExecutor())
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(jdkClient);
        factory.setReadTimeout(Duration.ofSeconds(10));

        String basicCreds = props.twilio().accountSid() + ":" + props.twilio().authToken();
        String authHeader = "Basic " + Base64.getEncoder()
                .encodeToString(basicCreds.getBytes(StandardCharsets.UTF_8));

        this.restClient = RestClient.builder()
                .baseUrl("https://api.twilio.com/2010-04-01")
                .requestFactory(factory)
                .defaultHeader("Authorization", authHeader)
                .build();
    }

    @Override
    @Async
    @ConcurrencyLimit(20)
    @Retryable(
            includes = {RestClientException.class},
            excludes = {HttpClientErrorException.class},
            maxRetries = 3,
            delay = 500,
            multiplier = 2.0
    )
    public void sendOtp(String phoneNumberE164, String otpCode, OtpChannel channel, OtpPurpose purpose, Duration ttl) {
        boolean isWhatsApp = channel == OtpChannel.WHATSAPP;
        String from = isWhatsApp
                ? ensureWhatsAppPrefix(props.twilio().whatsappFrom())
                : props.twilio().smsFrom();
        String to = isWhatsApp ? ensureWhatsAppPrefix(phoneNumberE164) : phoneNumberE164;

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("From", from);
        form.add("To", to);

        String contentSid = props.twilio().whatsappContentSid();
        if (isWhatsApp && contentSid != null && !contentSid.isBlank()) {
            // Twilio WhatsApp Content Template API (required for business-initiated messages)
            form.add("ContentSid", contentSid.trim());
            form.add("ContentVariables", "{\"1\":\"" + otpCode + "\"}");
        } else {
            form.add("Body", buildMessage(otpCode, purpose, ttl));
        }

        restClient.post()
                .uri("/Accounts/{sid}/Messages.json", props.twilio().accountSid())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .toBodilessEntity();

        log.info("Sent {} OTP via Twilio to {}", channel, phoneNumberE164);
    }

    private String buildMessage(String otpCode, OtpPurpose purpose, Duration ttl) {
        long mins = Math.max(1, ttl.toMinutes());
        String app = props.appName();
        return switch (purpose) {
            case EMAIL_VERIFICATION, PHONE_VERIFICATION ->
                    "Your " + app + " verification code is " + otpCode + ". It expires in " + mins + " min.";
            case LOGIN_MFA ->
                    "Your " + app + " sign-in code is " + otpCode + ". It expires in " + mins + " min.";
            case PASSWORD_RESET ->
                    "Your " + app + " password reset code is " + otpCode + ". It expires in " + mins + " min.";
        };
    }

    private String ensureWhatsAppPrefix(String number) {
        return number.startsWith("whatsapp:") ? number : "whatsapp:" + number;
    }
}
