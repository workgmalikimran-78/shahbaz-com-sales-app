package com.shahbazcom.sales.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.shahbazcom.sales.domain.service.DeliveryResult;
import com.shahbazcom.sales.domain.service.FileAttachment;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * Verifies the exact HTTP request WhatsAppBusinessApiSender builds against a stubbed server -
 * this proves the request matches Meta's documented Cloud API contract (URL, bearer auth header,
 * JSON body shape) for the approved-template send path (see docs/WHATSAPP_TEMPLATE_SETUP.md). It
 * does NOT prove the real Meta endpoint accepts it; no live Meta Business account/phone
 * number/access token/approved template exists in this environment. See
 * docs/IMPLEMENTATION_PLAN.md Phase 7 for exactly what that limitation means.
 */
class WhatsAppBusinessApiSenderTest {

    /**
     * The invoice PDF must be sent as a real WhatsApp template document header, which per Meta's
     * Cloud API contract is a two-step process: upload the file to /media first (returns a media
     * id), then reference that id in the template message. Exact multipart body bytes aren't
     * asserted (the boundary is randomly generated per request) - URL/method/content-type for the
     * upload, and the full JSON body for the follow-up message, are.
     */
    @Test
    void sendsTheInvoicePdfAsATemplateDocumentHeaderViaTheTwoStepMediaUploadFlow() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://graph.facebook.com/v20.0/1234567890/media"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-access-token"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.MULTIPART_FORM_DATA))
                .andRespond(withSuccess(
                        """
                        {"id":"media-id-123"}
                        """,
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://graph.facebook.com/v20.0/1234567890/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-access-token"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content()
                        .json(
                                """
                                {
                                  "messaging_product": "whatsapp",
                                  "to": "15551234567",
                                  "type": "template",
                                  "template": {
                                    "name": "invoice_notification",
                                    "language": {"code": "en_US"},
                                    "components": [
                                      {
                                        "type": "header",
                                        "parameters": [
                                          {"type": "document", "document": {"id": "media-id-123", "filename": "INV-000042.pdf"}}
                                        ]
                                      },
                                      {
                                        "type": "body",
                                        "parameters": [
                                          {"type": "text", "text": "Jane Doe"},
                                          {"type": "text", "text": "INV-000042"},
                                          {"type": "text", "text": "1500.00"}
                                        ]
                                      }
                                    ]
                                  }
                                }
                                """))
                .andRespond(withSuccess(
                        """
                        {"messages":[{"id":"wamid.DOC456"}]}
                        """,
                        MediaType.APPLICATION_JSON));

        WhatsAppBusinessApiSender sender = new WhatsAppBusinessApiSender(
                builder, "https://graph.facebook.com/v20.0", "1234567890", "test-access-token",
                "invoice_notification", "payment_notification", "en_US");
        FileAttachment pdf = new FileAttachment(
                "INV-000042.pdf", "%PDF-1.4 fake".getBytes(StandardCharsets.UTF_8), "application/pdf");

        DeliveryResult result = sender.sendInvoiceNotification("15551234567", "Jane Doe", "INV-000042", "1500.00", pdf);

        assertThat(result.success()).isTrue();
        assertThat(result.providerMessageId()).isEqualTo("wamid.DOC456");
        server.verify();
    }

    /** Same two-step flow as invoice notifications, but against the separate payment template name. */
    @Test
    void sendsThePaymentReceiptAsATemplateDocumentHeaderUsingThePaymentTemplate() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://graph.facebook.com/v20.0/1234567890/media"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        """
                        {"id":"media-id-456"}
                        """,
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://graph.facebook.com/v20.0/1234567890/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content()
                        .json(
                                """
                                {
                                  "messaging_product": "whatsapp",
                                  "to": "15551234567",
                                  "type": "template",
                                  "template": {
                                    "name": "payment_notification",
                                    "language": {"code": "en_US"},
                                    "components": [
                                      {
                                        "type": "header",
                                        "parameters": [
                                          {"type": "document", "document": {"id": "media-id-456", "filename": "PMT-000007.pdf"}}
                                        ]
                                      },
                                      {
                                        "type": "body",
                                        "parameters": [
                                          {"type": "text", "text": "Jane Doe"},
                                          {"type": "text", "text": "PMT-000007"},
                                          {"type": "text", "text": "400.00"}
                                        ]
                                      }
                                    ]
                                  }
                                }
                                """))
                .andRespond(withSuccess(
                        """
                        {"messages":[{"id":"wamid.PMT456"}]}
                        """,
                        MediaType.APPLICATION_JSON));

        WhatsAppBusinessApiSender sender = new WhatsAppBusinessApiSender(
                builder, "https://graph.facebook.com/v20.0", "1234567890", "test-access-token",
                "invoice_notification", "payment_notification", "en_US");
        FileAttachment pdf = new FileAttachment(
                "PMT-000007.pdf", "%PDF-1.4 fake".getBytes(StandardCharsets.UTF_8), "application/pdf");

        DeliveryResult result = sender.sendPaymentNotification("15551234567", "Jane Doe", "PMT-000007", "400.00", pdf);

        assertThat(result.success()).isTrue();
        assertThat(result.providerMessageId()).isEqualTo("wamid.PMT456");
        server.verify();
    }

    @Test
    void returnsAFailureWithoutMakingAnyHttpCallWhenCredentialsAreUnset() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        WhatsAppBusinessApiSender sender = new WhatsAppBusinessApiSender(
                builder, "https://graph.facebook.com/v20.0", "", "", "invoice_notification", "payment_notification", "en_US");
        FileAttachment pdf = new FileAttachment(
                "INV-000042.pdf", "%PDF-1.4 fake".getBytes(StandardCharsets.UTF_8), "application/pdf");

        DeliveryResult result = sender.sendInvoiceNotification("15551234567", "Jane Doe", "INV-000042", "1500.00", pdf);

        assertThat(result.success()).isFalse();
        assertThat(result.errorMessage()).contains("not configured");
        server.verify(); // no expectations registered - verifies zero requests were made
    }

    @Test
    void returnsAFailureWithoutMakingAnyHttpCallWhenNoAttachmentIsAvailable() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        WhatsAppBusinessApiSender sender = new WhatsAppBusinessApiSender(
                builder, "https://graph.facebook.com/v20.0", "1234567890", "test-access-token",
                "invoice_notification", "payment_notification", "en_US");

        DeliveryResult result = sender.sendInvoiceNotification("15551234567", "Jane Doe", "INV-000042", "1500.00", null);

        assertThat(result.success()).isFalse();
        assertThat(result.errorMessage()).contains("document header");
        server.verify(); // no expectations registered - verifies zero requests were made
    }
}
