package com.shahbazcom.sales.infrastructure.notification;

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
 * When a FileAttachment is given (the invoice PDF), this is a real two-step send per Meta's
 * documented contract: upload the file to POST /{phone-number-id}/media (multipart, returns a
 * media id), then send a "document" message referencing that id - not a plain text message with
 * the PDF merely mentioned. This has NOT been tested against the real Meta endpoint - doing so
 * requires a verified Meta Business account, a registered phone number, and a live access
 * token, none of which exist in this environment (unlike email, there is no equivalent to an
 * embedded GreenMail test server for the WhatsApp Cloud API). What IS verified
 * (WhatsAppBusinessApiSenderTest): the exact requests this class builds - both the media upload
 * and the message send, URL/headers/body - match Meta's documented contract, using a stubbed
 * HTTP server. See docs/IMPLEMENTATION_PLAN.md Phase 7.
 */
@Component
public class WhatsAppBusinessApiSender implements WhatsAppSender {

    private final RestClient restClient;
    private final String phoneNumberId;
    private final String accessToken;

    public WhatsAppBusinessApiSender(
            RestClient.Builder restClientBuilder,
            @Value("${app.notifications.whatsapp.api-base-url:https://graph.facebook.com/v20.0}") String apiBaseUrl,
            @Value("${app.notifications.whatsapp.phone-number-id:}") String phoneNumberId,
            @Value("${app.notifications.whatsapp.access-token:}") String accessToken) {
        this.restClient = restClientBuilder.baseUrl(apiBaseUrl).build();
        this.phoneNumberId = phoneNumberId;
        this.accessToken = accessToken;
    }

    @Override
    public DeliveryResult send(String toNumber, String body, FileAttachment attachment) {
        if (phoneNumberId.isBlank() || accessToken.isBlank()) {
            return DeliveryResult.failure(
                    "WhatsApp Business API is not configured (phone-number-id/access-token unset) - message was not sent.");
        }
        try {
            WhatsAppMessageRequest message = attachment != null
                    ? buildDocumentMessage(toNumber, body, attachment)
                    : new WhatsAppMessageRequest(toNumber, new WhatsAppText(body), null);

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

    private WhatsAppMessageRequest buildDocumentMessage(String toNumber, String caption, FileAttachment attachment) {
        String mediaId = uploadMedia(attachment);
        return new WhatsAppMessageRequest(
                toNumber, null, new WhatsAppDocument(mediaId, attachment.filename(), caption));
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

    private record WhatsAppMessageRequest(
            @JsonProperty("messaging_product") String messagingProduct,
            String to,
            String type,
            WhatsAppText text,
            WhatsAppDocument document) {
        WhatsAppMessageRequest(String to, WhatsAppText text, WhatsAppDocument document) {
            this("whatsapp", to, document != null ? "document" : "text", text, document);
        }
    }

    private record WhatsAppText(String body) {}

    private record WhatsAppDocument(String id, String filename, String caption) {}

    private record WhatsAppMessageResponse(List<WhatsAppMessageId> messages) {}

    private record WhatsAppMessageId(String id) {}

    private record MediaUploadResponse(String id) {}
}
