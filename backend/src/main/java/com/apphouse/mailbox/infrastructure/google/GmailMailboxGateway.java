package com.apphouse.mailbox.infrastructure.google;

import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailMessage;
import com.apphouse.mailbox.domain.model.MailboxMessagePage;
import com.apphouse.mailbox.domain.model.MailMessagePart;
import com.apphouse.mailbox.domain.model.MailMessageQuery;
import com.apphouse.mailbox.domain.model.MailMessageSummary;
import com.apphouse.mailbox.domain.model.MailboxGatewayException;
import com.apphouse.mailbox.domain.port.out.MailboxGateway;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Adaptador REST de solo lectura de {@link MailboxGateway} contra Gmail. Solo realiza peticiones
 * {@code GET}; nunca modifica, envía ni elimina correos. No registra tokens, contenido de correos
 * ni adjuntos.
 */
public class GmailMailboxGateway implements MailboxGateway {

    static final String BASE_URL = "https://gmail.googleapis.com/gmail/v1";
    static final String ROOT_PART_ID = "root";
    private static final int HTTP_UNAUTHORIZED = 401;
    private static final int HTTP_FORBIDDEN = 403;

    private final RestClient restClient;

    public GmailMailboxGateway(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public MailboxMessagePage listMessages(String accessToken, MailMessageQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("Mail message query is required");
        }
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(BASE_URL)
                .pathSegment("users", "me", "messages")
                .queryParam("maxResults", query.maxResults());
        if (hasText(query.pageToken())) {
            builder.queryParam("pageToken", query.pageToken());
        }
        if (hasText(query.search())) {
            builder.queryParam("q", query.search());
        }
        MessageListResponse response = get(
                accessToken, builder.build().encode().toUri(), MessageListResponse.class);
        List<MailMessageSummary> messages = new ArrayList<>();
        if (response.messages() != null) {
            for (MessageRef ref : response.messages()) {
                if (ref == null || !hasText(ref.id())) {
                    continue;
                }
                GmailMessageResponse message = get(
                        accessToken, fullMessageUri(ref.id()), GmailMessageResponse.class);
                messages.add(toSummary(message, ref));
            }
        }
        return new MailboxMessagePage(messages, blankToNull(response.nextPageToken()));
    }

    @Override
    public MailMessage getMessage(String accessToken, String messageId) {
        requireMessageId(messageId);
        GmailMessageResponse response = get(
                accessToken, fullMessageUri(messageId), GmailMessageResponse.class);
        return toMessage(response);
    }

    @Override
    public MailAttachment downloadAttachment(String accessToken, String messageId, String partId) {
        requireMessageId(messageId);
        if (!hasText(partId)) {
            throw new MailboxGatewayException("Attachment partId is required");
        }
        GmailMessageResponse message = get(
                accessToken, fullMessageUri(messageId), GmailMessageResponse.class);
        PayloadResponse part = findPart(message.payload(), partId);
        if (part == null || part.body() == null || !hasText(part.body().attachmentId())) {
            throw new MailboxGatewayException("Gmail attachment part was not found");
        }
        URI attachmentUri = UriComponentsBuilder
                .fromUriString(BASE_URL)
                .pathSegment(
                        "users", "me", "messages", messageId, "attachments",
                        part.body().attachmentId())
                .build()
                .encode()
                .toUri();
        AttachmentResponse attachment = get(
                accessToken, attachmentUri, AttachmentResponse.class);
        if (!hasText(attachment.data())) {
            throw new MailboxGatewayException("Gmail attachment response did not include data");
        }
        byte[] content;
        try {
            content = Base64.getUrlDecoder().decode(attachment.data());
        } catch (IllegalArgumentException ex) {
            throw new MailboxGatewayException("Gmail attachment data is not valid Base64", ex);
        }
        return new MailAttachment(
                blankToNull(part.filename()), blankToNull(part.mimeType()), content);
    }

    private <T> T get(String accessToken, URI uri, Class<T> responseType) {
        if (!hasText(accessToken)) {
            throw new GoogleAuthRejectedException("Gmail access token is required");
        }
        try {
            T body = restClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .onStatus(status -> status.value() == HTTP_UNAUTHORIZED
                                    || status.value() == HTTP_FORBIDDEN,
                            (request, response) -> {
                                throw new GoogleAuthRejectedException(
                                        "Gmail authentication rejected");
                            })
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new MailboxGatewayException(
                                "Gmail request failed with status "
                                        + response.getStatusCode().value());
                    })
                    .body(responseType);
            if (body == null) {
                throw new MailboxGatewayException("Gmail response was empty");
            }
            return body;
        } catch (GoogleAuthRejectedException | MailboxGatewayException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new MailboxGatewayException("Gmail request failed", ex);
        }
    }

    private static URI fullMessageUri(String messageId) {
        return UriComponentsBuilder
                .fromUriString(BASE_URL)
                .pathSegment("users", "me", "messages", messageId)
                .queryParam("format", "full")
                .build()
                .encode()
                .toUri();
    }

    private static void requireMessageId(String messageId) {
        if (!hasText(messageId)) {
            throw new IllegalArgumentException("Message id is required");
        }
    }

    private static MailMessageSummary toSummary(GmailMessageResponse message, MessageRef ref) {
        return new MailMessageSummary(
                hasText(message.id()) ? message.id() : ref.id(),
                hasText(message.threadId()) ? message.threadId() : blankToNull(ref.threadId()),
                header(message.payload(), "Subject"),
                header(message.payload(), "From"),
                splitRecipients(header(message.payload(), "To")),
                parseInternalDate(message.internalDate()),
                message.snippet(),
                hasAttachments(message.payload()),
                mapParts(message.payload()));
    }

    private static MailMessage toMessage(GmailMessageResponse message) {
        return new MailMessage(
                blankToNull(message.id()),
                blankToNull(message.threadId()),
                header(message.payload(), "Subject"),
                header(message.payload(), "From"),
                splitRecipients(header(message.payload(), "To")),
                parseInternalDate(message.internalDate()),
                message.snippet(),
                hasAttachments(message.payload()),
                extractBody(message.payload()),
                mapParts(message.payload()));
    }

    private static List<MailMessagePart> mapParts(PayloadResponse payload) {
        return mapParts(payload, true);
    }

    private static List<MailMessagePart> mapParts(PayloadResponse payload, boolean includeRoot) {
        if (payload == null) {
            return List.of();
        }
        List<MailMessagePart> parts = new ArrayList<>();
        if (includeRoot && isAttachment(payload)) {
            String partId = hasText(payload.partId())
                    ? payload.partId()
                    : ROOT_PART_ID;
            parts.add(toPart(payload, partId));
        }
        parts.addAll(mapChildParts(payload));
        return List.copyOf(parts);
    }

    private static List<MailMessagePart> mapChildParts(PayloadResponse payload) {
        if (payload.parts() == null || payload.parts().isEmpty()) {
            return List.of();
        }
        return payload.parts().stream()
                .map(child -> toPart(child, blankToNull(child.partId())))
                .toList();
    }

    private static MailMessagePart toPart(PayloadResponse payload, String partId) {
        BodyResponse body = payload.body();
        long size = body != null && body.size() != null ? body.size() : 0L;
        String attachmentId = body == null ? null : blankToNull(body.attachmentId());
        return new MailMessagePart(
                partId,
                blankToNull(payload.mimeType()),
                blankToNull(payload.filename()),
                size,
                attachmentId,
                mapParts(payload, false));
    }

    private static boolean isAttachment(PayloadResponse payload) {
        return payload != null
                && (hasText(payload.filename())
                        || (payload.body() != null && hasText(payload.body().attachmentId())));
    }

    private static boolean hasAttachments(PayloadResponse payload) {
        if (payload == null) {
            return false;
        }
        if (isAttachment(payload)) {
            return true;
        }
        if (payload.parts() != null) {
            for (PayloadResponse child : payload.parts()) {
                if (hasAttachments(child)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String extractBody(PayloadResponse payload) {
        String plain = findBody(payload, "text/plain");
        if (plain != null) {
            return plain;
        }
        return findBody(payload, "text/html");
    }

    private static String findBody(PayloadResponse payload, String mimeType) {
        if (payload == null) {
            return null;
        }
        if (mimeType.equalsIgnoreCase(payload.mimeType())
                && payload.body() != null
                && hasText(payload.body().data())) {
            return decodeText(payload.body().data());
        }
        if (payload.parts() != null) {
            for (PayloadResponse child : payload.parts()) {
                String found = findBody(child, mimeType);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static String decodeText(String data) {
        try {
            return new String(
                    Base64.getUrlDecoder().decode(data), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw new MailboxGatewayException("Gmail message body is not valid Base64", ex);
        }
    }

    private static PayloadResponse findPart(PayloadResponse payload, String partId) {
        if (payload == null) {
            return null;
        }
        if (ROOT_PART_ID.equals(partId)) {
            return payload;
        }
        return findPartInTree(payload, partId);
    }

    private static PayloadResponse findPartInTree(PayloadResponse payload, String partId) {
        if (payload == null) {
            return null;
        }
        if (partId.equals(payload.partId())) {
            return payload;
        }
        if (payload.parts() != null) {
            for (PayloadResponse child : payload.parts()) {
                PayloadResponse found = findPartInTree(child, partId);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static String header(PayloadResponse payload, String name) {
        if (payload == null || payload.headers() == null) {
            return null;
        }
        for (HeaderResponse header : payload.headers()) {
            if (header != null && header.name() != null && header.name().equalsIgnoreCase(name)) {
                return blankToNull(header.value());
            }
        }
        return null;
    }

    private static List<String> splitRecipients(String raw) {
        if (!hasText(raw)) {
            return List.of();
        }
        List<String> recipients = new ArrayList<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                recipients.add(trimmed);
            }
        }
        return recipients;
    }

    private static Instant parseInternalDate(String internalDate) {
        if (!hasText(internalDate)) {
            return null;
        }
        try {
            return Instant.ofEpochMilli(Long.parseLong(internalDate.trim()));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String blankToNull(String value) {
        return hasText(value) ? value : null;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record MessageListResponse(
            List<MessageRef> messages, String nextPageToken) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record MessageRef(String id, String threadId) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GmailMessageResponse(
            String id,
            String threadId,
            String snippet,
            String internalDate,
            PayloadResponse payload) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record PayloadResponse(
            String partId,
            String mimeType,
            String filename,
            List<HeaderResponse> headers,
            BodyResponse body,
            List<PayloadResponse> parts) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record HeaderResponse(String name, String value) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record BodyResponse(Long size, String data, String attachmentId) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record AttachmentResponse(String data, Long size) {
    }
}
