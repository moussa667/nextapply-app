package com.nextapply.shared.mail;

import jakarta.mail.internet.InternetAddress;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class TransactionalEmailService {

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public TransactionalEmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.from:${spring.mail.username:}}") String fromAddress
    ) {
        this.mailSender = mailSender;
        this.fromAddress = trimToNull(fromAddress);
    }

    public void sendPlainText(String recipient, String subject, String body) {
        String normalizedRecipient = trimToNull(recipient);
        String normalizedSubject = trimToNull(subject);
        String normalizedBody = trimToNull(body);

        if (normalizedRecipient == null) {
            throw new IllegalArgumentException("Email recipient is required");
        }

        if (normalizedSubject == null) {
            throw new IllegalArgumentException("Email subject is required");
        }

        if (normalizedBody == null) {
            throw new IllegalArgumentException("Email body is required");
        }

        String sender = resolveFromAddress();

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setReplyTo(sender);
        message.setTo(normalizedRecipient);
        message.setSubject(normalizedSubject);
        message.setText(normalizedBody);

        mailSender.send(message);
        log.info("Transactional email sent to {} with subject {}", normalizedRecipient, normalizedSubject);
    }

    private String resolveFromAddress() {
        if (fromAddress == null) {
            throw new IllegalStateException(
                    "SMTP sender address is missing. Configure app.mail.from or spring.mail.username."
            );
        }

        try {
            return new InternetAddress(fromAddress, true).getAddress();
        } catch (Exception exception) {
            throw new IllegalStateException("SMTP sender address is invalid: " + fromAddress, exception);
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }
}
