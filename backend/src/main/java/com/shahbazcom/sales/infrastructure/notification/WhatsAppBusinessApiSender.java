package com.shahbazcom.sales.infrastructure.notification;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.shahbazcom.sales.domain.service.DeliveryResult;
import com.shahbazcom.sales.domain.service.FileAttachment;
import com.shahbazcom.sales.domain.service.WhatsAppSender;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Sends via the official WhatsApp Business Cloud API (Meta Graph API), per the spec's
 * requirement that this be the official API, not an unofficial/unsupported client library.
 *
 * <p>Invoice notifications are always business-initiated (the customer never messages first), so
 * WhatsApp's 24-hour customer service window policy (error 131047 "Re-engagement message") would
 * reject a free-form text/document send to almost every real customer. The only reliable path is
 * a pre-approved message template with a dynamic document header carrying the invoice PDF - see
 * docs/WHATSAPP_TEMPLATE_SETUP.md for the exact template to create in Meta Business Manager. This
 * still uses the same documented two-step contract for the PDF itself: upload to
 * POST /{phone-number-id}/media first (returns a media id), then reference that id in the
 * template's header component. Verified against a stubbed HTTP server
 * (WhatsAppBusinessApiSenderTest), not yet against a live Meta endpoint with an approved template
 * - see docs/IMPLEMENTATION_PLAN.md Phase 7.
 */
@Component
public class WhatsAppBusinessApiSender implements WhatsAppSender {

    private final RestClient restClient;
    private final String phoneNumberId;
    private final String accessToken;
    private final String invoiceTemplateName;
    private final String paymentTemplateName;
    private final String templateLanguage;

    public WhatsAppBusinessApiSender(
            RestClient.Builder restClientBuilder,
            @Value("${app.notifications.whatsapp.api-base-url:https://graph.facebook.com/v20.0}") String apiBaseUrl,
            @Value("${app.notifications.whatsapp.phone-number-id:}") String phoneNumberId,
            @Value("${app.notifications.whatsapp.access-token:}") String accessToken,
            @Value("${app.notifications.whatsapp.invoice-template-name:invoice_notification}") String invoiceTemplateName,
            @Value("${app.notifications.whatsapp.payment-template-name:payment_notification}") String paymentTemplateName,
            @Value("${app.notifications.whatsapp.invoice-template-language:en_US}") String templateLanguage) {
        this.restClient = restClientBuilder.baseUrl(apiBaseUrl).build();
        this.phoneNumberId = phoneNumberId;
        this.accessToken = accessToken;
        this.invoiceTemplateName = invoiceTemplateName;
        this.paymentTemplateName = paymentTemplateName;
        this.templateLanguage = templateLanguage;
    }

    @Override
    public DeliveryResult sendInvoiceNotification(
            String toNumber, String customerName, String invoiceNumber, String totalAmount, FileAttachment attachment) {
        return sendDocumentTemplateMessage(
                toNumber, invoiceTemplateName, attachment, List.of(customerName, invoiceNumber, totalAmount));
    }

    @Override
    public DeliveryResult sendPaymentNotification(
            String toNumber, String customerName, String paymentNumber, String totalAmount, FileAttachment attachment) {
        return sendDocumentTemplateMessage(
                toNumber, paymentTemplateName, attachment, List.of(customerName, paymentNumber, totalAmount));
    }

    /**
     * Shared by both notification types: upload the PDF as the template's document header, then
     * send the template message with the given fixed body text parameters (both of today's
     * templates use the same 3-parameter shape - customer name, document number, amount).
     */
    private DeliveryResult sendDocumentTemplateMessage(
            String toNumber, String templateName, FileAttachment attachment, List<String> bodyTextParams) {
        if (phoneNumberId.isBlank() || accessToken.isBlank()) {
            return DeliveryResult.failure(
                    "WhatsApp Business API is not configured (phone-number-id/access-token unset) - message was not sent.");
        }
        if (attachment == null) {
            return DeliveryResult.failure(
                    "The document PDF was not available, and the approved WhatsApp template requires a document header"
                            + " - message was not sent.");
        }
        try {
            String mediaId = uploadMedia(attachment);
            WhatsAppTemplateMessageRequest message = new WhatsAppTemplateMessageRequest(
                    toNumber,
                    new WhatsAppTemplate(
                            templateName,
                            new WhatsAppTemplateLanguage(templateLanguage),
                            List.of(
                                    new WhatsAppTemplateComponent(
                                            "header",
                                            List.of(WhatsAppTemplateParameter.document(mediaId, attachment.filename()))),
                                    new WhatsAppTemplateComponent(
                                            "body",
                                            bodyTextParams.stream()
                                                    .map(WhatsAppTemplateParameter::text)
                                                    .toList()))));

            WhatsAppMessageResponse response = restClient
                    .post()
                    .uri("/{phoneNumberId}/messages", phoneNumberId)
                    .header("Authorization", "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(message)
                    .retrieve()
                    .body(WhatsAppMessageResponse.class);

            String messageId =
                    response != null && response.messages() != null && !response.messages().isEmpty()
                            ? response.messages().get(0).id()
                            : null;
            return DeliveryResult.success(messageId);
        } catch (RestClientException e) {
            return DeliveryResult.failure(e.getMessage());
        }
    }

    private String uploadMedia(FileAttachment attachment) {
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("messaging_product", "whatsapp");
        builder.part("type", attachment.contentType());
        builder.part("file", new ByteArrayResource(attachment.content()) {
                    @Override
                    public String getFilename() {
                        return attachment.filename();
                    }
                })
                .contentType(MediaType.parseMediaType(attachment.contentType()));
        MultiValueMap<String, org.springframework.http.HttpEntity<?>> multipartBody = builder.build();

        MediaUploadResponse response = restClient
                .post()
                .uri("/{phoneNumberId}/media", phoneNumberId)
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(multipartBody)
                .retrieve()
                .body(MediaUploadResponse.class);
        if (response == null || response.id() == null) {
            throw new IllegalStateException("WhatsApp media upload returned no media id");
        }
        return response.id();
    }

    private record WhatsAppTemplateMessageRequest(
            @JsonProperty("messaging_product") String messagingProduct,
            String to,
            String type,
            WhatsAppTemplate template) {
        WhatsAppTemplateMessageRequest(String to, WhatsAppTemplate template) {
            this("whatsapp", to, "template", template);
        }
    }

    private record WhatsAppTemplate(String name, WhatsAppTemplateLanguage language, List<WhatsAppTemplateComponent> components) {}

    private record WhatsAppTemplateLanguage(String code) {}

    private record WhatsAppTemplateComponent(String type, List<WhatsAppTemplateParameter> parameters) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record WhatsAppTemplateParameter(String type, String text, WhatsAppTemplateDocument document) {
        static WhatsAppTemplateParameter text(String value) {
            return new WhatsAppTemplateParameter("text", value, null);
        }

        static WhatsAppTemplateParameter document(String mediaId, String filename) {
            return new WhatsAppTemplateParameter("document", null, new WhatsAppTemplateDocument(mediaId, filename));
        }
    }

    private record WhatsAppTemplateDocument(String id, String filename) {}

    private record WhatsAppMessageResponse(List<WhatsAppMessageId> messages) {}

    private record WhatsAppMessageId(String id) {}

    private record MediaUploadResponse(String id) {}
}
