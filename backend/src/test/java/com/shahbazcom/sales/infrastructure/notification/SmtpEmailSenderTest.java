package com.shahbazcom.sales.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.shahbazcom.sales.domain.service.DeliveryResult;
import com.shahbazcom.sales.domain.service.FileAttachment;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Proves SmtpEmailSender actually sends a real email over SMTP and a real mail server actually
 * receives it - using GreenMail, an embedded test SMTP server, standing in for a production
 * provider (SES, SendGrid SMTP, etc.) that no credentials exist for in this environment. This is
 * strictly stronger evidence than mocking JavaMailSender: the message is serialized, sent over a
 * real socket, and parsed back by a real SMTP server. See docs/IMPLEMENTATION_PLAN.md Phase 7.
 */
class SmtpEmailSenderTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication());

    @Test
    void sendsAnEmailThatTheTestSmtpServerActuallyReceives() throws Exception {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost("localhost");
        mailSender.setPort(greenMail.getSmtp().getPort());

        SmtpEmailSender sender = new SmtpEmailSender(mailSender, "invoices@shahbazcom.example");

        DeliveryResult result =
                sender.send("customer@example.com", "Invoice INV-000042", "Your invoice total is 11.00", null);

        assertThat(result.success()).isTrue();
        greenMail.waitForIncomingEmail(5000, 1);
        MimeMessage[] received = greenMail.getReceivedMessages();
        assertThat(received).hasSize(1);
        assertThat(received[0].getSubject()).isEqualTo("Invoice INV-000042");
        assertThat(received[0].getAllRecipients()[0].toString()).isEqualTo("customer@example.com");
        assertThat(GreenMailUtil.getBody(received[0])).contains("11.00");
    }

    @Test
    void sendsTheInvoicePdfAsARealAttachmentNotJustMentionedInText() throws Exception {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost("localhost");
        mailSender.setPort(greenMail.getSmtp().getPort());
        SmtpEmailSender sender = new SmtpEmailSender(mailSender, "invoices@shahbazcom.example");
        byte[] pdfBytes = "%PDF-1.4 fake invoice content".getBytes(StandardCharsets.UTF_8);

        DeliveryResult result = sender.send(
                "customer@example.com",
                "Invoice INV-000042",
                "Please find your invoice attached.",
                new FileAttachment("INV-000042.pdf", pdfBytes, "application/pdf"));

        assertThat(result.success()).isTrue();
        greenMail.waitForIncomingEmail(5000, 1);
        MimeMessage received = greenMail.getReceivedMessages()[0];
        assertThat(received.getContent()).isInstanceOf(Multipart.class);
        Multipart multipart = (Multipart) received.getContent();

        BodyPart attachmentPart = null;
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart part = multipart.getBodyPart(i);
            if ("INV-000042.pdf".equals(part.getFileName())) {
                attachmentPart = part;
            }
        }
        assertThat(attachmentPart).as("PDF attachment part").isNotNull();
        assertThat(attachmentPart.getContentType()).contains("application/pdf");
        byte[] attachmentBytes = attachmentPart.getInputStream().readAllBytes();
        assertThat(new String(attachmentBytes, StandardCharsets.UTF_8)).isEqualTo("%PDF-1.4 fake invoice content");
    }

    @Test
    void returnsAFailureWithoutAttemptingAConnectionWhenHostIsUnconfigured() {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        // host left null/blank - simulates MAIL_HOST unset in production

        SmtpEmailSender sender = new SmtpEmailSender(mailSender, "invoices@shahbazcom.example");

        DeliveryResult result = sender.send("customer@example.com", "Subject", "Body", null);

        assertThat(result.success()).isFalse();
        assertThat(result.errorMessage()).contains("not configured");
    }
}
