package com.shahbazcom.sales.infrastructure.notification;

import com.shahbazcom.sales.domain.service.DeliveryResult;
import com.shahbazcom.sales.domain.service.EmailSender;
import com.shahbazcom.sales.domain.service.FileAttachment;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/**
 * Real SMTP delivery via Spring's JavaMailSender - the same abstraction a production SMTP
 * relay (SES, SendGrid SMTP, etc.) would use, configured entirely through spring.mail.* / the
 * MAIL_HOST/MAIL_PORT/MAIL_USERNAME/MAIL_PASSWORD env vars (see backend/README.md). No real
 * mail provider credentials exist in this environment - SmtpEmailSenderTest proves this class
 * actually sends (with a PDF attachment) and a real SMTP server actually receives it, using an
 * embedded GreenMail test server standing in for that provider. Swapping those env vars for a
 * real provider's SMTP relay requires no code change.
 */
@Component
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public SmtpEmailSender(
            JavaMailSender mailSender,
            @Value("${app.notifications.email.from:invoices@shahbazcom.example}") String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    @Override
    public DeliveryResult send(String toAddress, String subject, String body, FileAttachment attachment) {
        if (!(mailSender instanceof JavaMailSenderImpl impl) || impl.getHost() == null || impl.getHost().isBlank()) {
            return DeliveryResult.failure("SMTP is not configured (MAIL_HOST is unset) - email was not sent.");
        }
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            // multipart=true is required for addAttachment to work, even when attachment is
            // null below - MimeMessageHelper has no way to switch a message from simple to
            // multipart after construction, so this is decided up front.
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, attachment != null);
            helper.setFrom(fromAddress);
            helper.setTo(toAddress);
            helper.setSubject(subject);
            helper.setText(body);
            if (attachment != null) {
                helper.addAttachment(attachment.filename(), new ByteArrayResource(attachment.content()), attachment.contentType());
            }
            mailSender.send(mimeMessage);
            return DeliveryResult.success(null);
        } catch (MailException | jakarta.mail.MessagingException e) {
            return DeliveryResult.failure(e.getMessage());
        }
    }
}
