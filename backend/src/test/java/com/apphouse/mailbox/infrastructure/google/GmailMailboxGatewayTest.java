package com.apphouse.mailbox.infrastructure.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.apphouse.mailbox.domain.model.GoogleAuthRejectedException;
import com.apphouse.mailbox.domain.model.MailAttachment;
import com.apphouse.mailbox.domain.model.MailMessage;
import com.apphouse.mailbox.domain.model.MailboxMessagePage;
import com.apphouse.mailbox.domain.model.MailMessagePart;
import com.apphouse.mailbox.domain.model.MailMessageQuery;
import com.apphouse.mailbox.domain.model.MailMessageSummary;
import com.apphouse.mailbox.domain.model.MailboxGatewayException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.response.MockRestResponseCreators;
import org.springframework.web.client.RestClient;

class GmailMailboxGatewayTest {

    private static final String GMAIL_BASE = "https://gmail.googleapis.com/gmail/v1";
    private static final long INTERNAL_DATE_MS = 1766656800000L;

    private MockRestServiceServer server;
    private GmailMailboxGateway gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new GmailMailboxGateway(builder.build());
    }

    @Test
    void listMessagesRequestsFullFormatForEachIdAndMapsSummaries() {
        server.expect(requestTo(allOf(
                        containsString(GMAIL_BASE + "/users/me/messages?"),
                        containsString("maxResults=2"),
                        containsString("pageToken=page-1"),
                        containsString("q=from"),
                        containsString("example.com"))))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer access-1"))
                .andRespond(withSuccess("""
                        {"messages":[{"id":"m1","threadId":"t1"},
                        {"id":"","threadId":"t2"},null],
                        "nextPageToken":"next-1"}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(allOf(
                        containsString(GMAIL_BASE + "/users/me/messages/m1?"),
                        containsString("format=full"),
                        not(containsString("format=metadata")),
                        not(containsString("metadataHeaders=")))))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(fullSummaryJson(), MediaType.APPLICATION_JSON));

        MailboxMessagePage page = gateway.listMessages(
                "access-1", new MailMessageQuery("from:user@example.com", 2, "page-1"));

        assertThat(page.nextPageToken()).isEqualTo("next-1");
        assertThat(page.messages()).hasSize(1);
        MailMessageSummary summary = page.messages().get(0);
        assertThat(summary.messageId()).isEqualTo("m1");
        assertThat(summary.threadId()).isEqualTo("t1");
        assertThat(summary.subject()).isEqualTo("Subject 1");
        assertThat(summary.sender()).isEqualTo("sender@example.com");
        assertThat(summary.recipients()).containsExactly("a@example.com", "b@example.com");
        assertThat(summary.receivedAt()).isEqualTo(Instant.ofEpochMilli(INTERNAL_DATE_MS));
        assertThat(summary.snippet()).isEqualTo("hello");
        assertThat(summary.hasAttachments()).isTrue();
        assertThat(summary.parts()).hasSize(2);
        MailMessagePart attachment = summary.parts().get(1);
        assertThat(attachment.partId()).isEqualTo("1");
        assertThat(attachment.mimeType()).isEqualTo("application/pdf");
        assertThat(attachment.filename()).isEqualTo("doc.pdf");
        assertThat(attachment.sizeBytes()).isEqualTo(3L);
        assertThat(attachment.attachmentId()).isEqualTo("att-1");
        assertThat(attachment.children()).isEmpty();
        server.verify();
    }

    @Test
    void listMessagesRequestsFullFormatSoAttachmentsAreDetectedAsRegression() {
        server.expect(requestTo(allOf(
                        containsString(GMAIL_BASE + "/users/me/messages?"),
                        containsString("maxResults=1"))))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"m4\",\"threadId\":\"t4\"}]}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(allOf(
                        containsString(GMAIL_BASE + "/users/me/messages/m4?"),
                        containsString("format=full"),
                        not(containsString("format=metadata")),
                        not(containsString("metadataHeaders")))))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(rootAttachmentJson("m4", ""),
                        MediaType.APPLICATION_JSON));

        MailboxMessagePage page = gateway.listMessages(
                "access-1", new MailMessageQuery(null, 1, null));

        assertThat(page.messages()).hasSize(1);
        MailMessageSummary summary = page.messages().get(0);
        assertThat(summary.hasAttachments()).isTrue();
        assertThat(summary.parts()).hasSize(1);
        MailMessagePart rootPart = summary.parts().get(0);
        assertThat(rootPart.partId()).isEqualTo("root");
        assertThat(rootPart.filename()).isEqualTo("root.pdf");
        assertThat(rootPart.mimeType()).isEqualTo("application/pdf");
        assertThat(rootPart.sizeBytes()).isEqualTo(7L);
        assertThat(rootPart.attachmentId()).isEqualTo("att-root");
        assertThat(rootPart.children()).isEmpty();
        server.verify();
    }

    @Test
    void listMessagesKeepsRootPartIdWhenRootAttachmentHasNonBlankPartId() {
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages?")))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"m5\",\"threadId\":\"t5\"}]}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(allOf(
                        containsString(GMAIL_BASE + "/users/me/messages/m5?"),
                        containsString("format=full"))))
                .andRespond(withSuccess(rootAttachmentJson("m5", "0"),
                        MediaType.APPLICATION_JSON));

        MailMessageSummary summary = gateway.listMessages(
                "access-1", new MailMessageQuery(null, 1, null)).messages().get(0);

        assertThat(summary.hasAttachments()).isTrue();
        assertThat(summary.parts()).hasSize(1);
        assertThat(summary.parts().get(0).partId()).isEqualTo("0");
        server.verify();
    }

    @Test
    void listMessagesBuildsUriWithoutOptionalParamsAndHandlesEmptyResponse() {
        server.expect(requestTo(allOf(
                        containsString(GMAIL_BASE + "/users/me/messages?"),
                        containsString("maxResults=5"),
                        not(containsString("pageToken=")),
                        not(containsString("q=")))))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"messages\":null,\"nextPageToken\":\"  \"}",
                        MediaType.APPLICATION_JSON));

        MailboxMessagePage page = gateway.listMessages(
                "access-1", new MailMessageQuery(null, 5, " "));

        assertThat(page.messages()).isEmpty();
        assertThat(page.nextPageToken()).isNull();
        server.verify();
    }

    @Test
    void listMessagesSkipsBlankIdsAndRejectsNullQuery() {
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages")))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"  \"}]}",
                        MediaType.APPLICATION_JSON));

        assertThat(gateway.listMessages(
                "access-1", new MailMessageQuery("", 1, null)).messages()).isEmpty();
        assertThatThrownBy(() -> gateway.listMessages(
                "access-1", null))
                .isInstanceOf(IllegalArgumentException.class);
        server.verify();
    }

    @Test
    void listMessagesMapsAuthGatewayAndNetworkErrors() {
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages")))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> gateway.listMessages(
                "access-1", new MailMessageQuery(null, 1, null)))
                .isInstanceOf(GoogleAuthRejectedException.class);

        setUp();
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages")))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> gateway.listMessages(
                "access-1", new MailMessageQuery(null, 1, null)))
                .isInstanceOf(GoogleAuthRejectedException.class);

        setUp();
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages")))
                .andRespond(MockRestResponseCreators.withStatus(
                        HttpStatus.INTERNAL_SERVER_ERROR));
        assertThatThrownBy(() -> gateway.listMessages(
                "access-1", new MailMessageQuery(null, 1, null)))
                .isInstanceOf(MailboxGatewayException.class)
                .hasMessageContaining("500");

        setUp();
        assertThatThrownBy(() -> gateway.listMessages(
                " ", new MailMessageQuery(null, 1, null)))
                .isInstanceOf(GoogleAuthRejectedException.class);
    }

    @Test
    void getMessageRequestsFullFormatAndExtractsPlainBodyAndParts() {
        server.expect(requestTo(allOf(
                        containsString(GMAIL_BASE + "/users/me/messages/m2?"),
                        containsString("format=full"))))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(fullMessageJson("text/html", "text/plain"),
                        MediaType.APPLICATION_JSON));

        MailMessage message = gateway.getMessage("access-1", "m2");

        assertThat(message.messageId()).isEqualTo("m2");
        assertThat(message.threadId()).isEqualTo("t2");
        assertThat(message.subject()).isEqualTo("Subject 2");
        assertThat(message.sender()).isEqualTo("sender2@example.com");
        assertThat(message.recipients()).containsExactly("c@example.com");
        assertThat(message.receivedAt()).isNull();
        assertThat(message.snippet()).isEqualTo("snippet-2");
        assertThat(message.hasAttachments()).isFalse();
        assertThat(message.body()).isEqualTo("plain body");
        assertThat(message.parts()).hasSize(2);
        server.verify();
    }

    @Test
    void getMessageFallsBackToHtmlBodyAndMapsBodyDecodeFailure() {
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages/m2")))
                .andRespond(withSuccess(htmlOnlyMessageJson(), MediaType.APPLICATION_JSON));
        assertThat(gateway.getMessage("access-1", "m2").body()).isEqualTo("<p>html</p>");

        setUp();
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages/m2")))
                .andRespond(withSuccess(invalidBase64BodyJson(), MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> gateway.getMessage("access-1", "m2"))
                .isInstanceOf(MailboxGatewayException.class)
                .hasMessageContaining("Base64");

        setUp();
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages/m2")))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> gateway.getMessage("access-1", "m2"))
                .isInstanceOf(GoogleAuthRejectedException.class);

        setUp();
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages/m2")))
                .andRespond(withSuccess("", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> gateway.getMessage("access-1", "m2"))
                .isInstanceOf(MailboxGatewayException.class);
    }

    @Test
    void getMessageValidatesArgumentsAndToken() {
        assertThatThrownBy(() -> gateway.getMessage("access-1", " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gateway.getMessage(" ", "m2"))
                .isInstanceOf(GoogleAuthRejectedException.class);
    }

    @Test
    void downloadAttachmentLocatesNestedPartAndDecodesUrlSafeBase64() {
        server.expect(requestTo(allOf(
                        containsString(GMAIL_BASE + "/users/me/messages/m3?"),
                        containsString("format=full"))))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(attachmentMessageJson(), MediaType.APPLICATION_JSON));
        server.expect(requestTo(
                        GMAIL_BASE + "/users/me/messages/m3/attachments/att-9"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"data\":\"SGVsbG8\",\"size\":5}",
                        MediaType.APPLICATION_JSON));

        MailAttachment attachment = gateway.downloadAttachment("access-1", "m3", "1.1");

        assertThat(attachment.filename()).isEqualTo("file.pdf");
        assertThat(attachment.mimeType()).isEqualTo("application/pdf");
        assertThat(attachment.content()).isEqualTo("Hello".getBytes(StandardCharsets.UTF_8));
        server.verify();
    }

    @Test
    void downloadAttachmentResolvesReservedRootPartIdToRootPayload() {
        server.expect(requestTo(allOf(
                        containsString(GMAIL_BASE + "/users/me/messages/m4?"),
                        containsString("format=full"))))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(rootAttachmentJson("m4", ""),
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(
                        GMAIL_BASE + "/users/me/messages/m4/attachments/att-root"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"data\":\"SGVsbG8\",\"size\":5}",
                        MediaType.APPLICATION_JSON));

        MailAttachment attachment = gateway.downloadAttachment("access-1", "m4", "root");

        assertThat(attachment.filename()).isEqualTo("root.pdf");
        assertThat(attachment.mimeType()).isEqualTo("application/pdf");
        assertThat(attachment.content()).isEqualTo("Hello".getBytes(StandardCharsets.UTF_8));
        server.verify();
    }

    @Test
    void downloadAttachmentRejectsMissingPartOrAttachmentData() {
        server.expect(requestTo(allOf(
                        containsString(GMAIL_BASE + "/users/me/messages/m3?"),
                        containsString("format=full"))))
                .andRespond(withSuccess(attachmentMessageJson(), MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> gateway.downloadAttachment("access-1", "m3", "9.9"))
                .isInstanceOf(MailboxGatewayException.class)
                .hasMessageContaining("not found");

        setUp();
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages/m3?")))
                .andRespond(withSuccess(attachmentMessageJson(), MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> gateway.downloadAttachment("access-1", "m3", "0"))
                .isInstanceOf(MailboxGatewayException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void downloadAttachmentRejectsInvalidAttachmentResponsesAndAuthErrors() {
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages/m3?")))
                .andRespond(withSuccess(attachmentMessageJson(), MediaType.APPLICATION_JSON));
        server.expect(requestTo(GMAIL_BASE + "/users/me/messages/m3/attachments/att-9"))
                .andRespond(withSuccess("{\"size\":5}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> gateway.downloadAttachment("access-1", "m3", "1.1"))
                .isInstanceOf(MailboxGatewayException.class)
                .hasMessageContaining("data");

        setUp();
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages/m3?")))
                .andRespond(withSuccess(attachmentMessageJson(), MediaType.APPLICATION_JSON));
        server.expect(requestTo(GMAIL_BASE + "/users/me/messages/m3/attachments/att-9"))
                .andRespond(withSuccess("{\"data\":\"not base64!!\"}",
                        MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> gateway.downloadAttachment("access-1", "m3", "1.1"))
                .isInstanceOf(MailboxGatewayException.class)
                .hasMessageContaining("Base64");

        setUp();
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages/m3?")))
                .andRespond(withSuccess(attachmentMessageJson(), MediaType.APPLICATION_JSON));
        server.expect(requestTo(GMAIL_BASE + "/users/me/messages/m3/attachments/att-9"))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> gateway.downloadAttachment("access-1", "m3", "1.1"))
                .isInstanceOf(GoogleAuthRejectedException.class);

        setUp();
        server.expect(requestTo(containsString(GMAIL_BASE + "/users/me/messages/m3?")))
                .andRespond(MockRestResponseCreators.withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        assertThatThrownBy(() -> gateway.downloadAttachment("access-1", "m3", "1.1"))
                .isInstanceOf(MailboxGatewayException.class);
    }

    @Test
    void downloadAttachmentValidatesIds() {
        assertThatThrownBy(() -> gateway.downloadAttachment("access-1", "m3", " "))
                .isInstanceOf(MailboxGatewayException.class);
        assertThatThrownBy(() -> gateway.downloadAttachment("access-1", " ", "1.1"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gateway.downloadAttachment(" ", "m3", "1.1"))
                .isInstanceOf(GoogleAuthRejectedException.class);
    }

    @Test
    void adapterSourceUsesOnlyReadEndpoints() throws IOException {
        String source = Files.readString(
                Path.of("src/main/java/com/apphouse/mailbox/infrastructure/google/"
                        + "GmailMailboxGateway.java"));
        assertThat(source)
                .doesNotContain("\"/send\"")
                .doesNotContain("\"/trash\"")
                .doesNotContain("\"/modify\"")
                .doesNotContain("sendMessage")
                .doesNotContain("deleteMessage");
    }

    private static String fullSummaryJson() {
        return """
                {
                  "id": "m1",
                  "threadId": "t1",
                  "snippet": "hello",
                  "internalDate": "%d",
                  "payload": {
                    "partId": "",
                    "mimeType": "multipart/alternative",
                    "filename": "",
                    "headers": [
                      {"name": "Subject", "value": "Subject 1"},
                      {"name": "From", "value": "sender@example.com"},
                      {"name": "To", "value": "a@example.com, b@example.com , "}
                    ],
                    "parts": [
                      {"partId": "0", "mimeType": "text/plain", "filename": "",
                       "body": {"size": 5, "data": "aGVsbG8"}},
                      {"partId": "1", "mimeType": "application/pdf", "filename": "doc.pdf",
                       "body": {"size": 3, "attachmentId": "att-1"}}
                    ]
                  }
                }
                """.formatted(INTERNAL_DATE_MS);
    }

    private static String fullMessageJson(String firstMime, String secondMime) {
        return """
                {
                  "id": "m2",
                  "threadId": "t2",
                  "snippet": "snippet-2",
                  "internalDate": "invalid-date",
                  "payload": {
                    "mimeType": "multipart/alternative",
                    "headers": [
                      {"name": "Subject", "value": "Subject 2"},
                      {"name": "From", "value": "sender2@example.com"},
                      {"name": "To", "value": "c@example.com"}
                    ],
                    "parts": [
                      {"partId": "0", "mimeType": "%s",
                       "body": {"size": 11, "data": "PHA-aHRtbDwvcD4"}},
                      {"partId": "1", "mimeType": "%s",
                       "body": {"size": 10, "data": "cGxhaW4gYm9keQ"}}
                    ]
                  }
                }
                """.formatted(firstMime, secondMime);
    }

    private static String htmlOnlyMessageJson() {
        return """
                {
                  "id": "m2",
                  "threadId": "t2",
                  "payload": {
                    "mimeType": "text/html",
                    "body": {"size": 11, "data": "PHA-aHRtbDwvcD4"}
                  }
                }
                """;
    }

    private static String invalidBase64BodyJson() {
        return """
                {
                  "id": "m2",
                  "threadId": "t2",
                  "payload": {
                    "mimeType": "text/plain",
                    "body": {"data": "not base64!!"}
                  }
                }
                """;
    }

    private static String rootAttachmentJson(String messageId, String partIdValue) {
        return """
                {
                  "id": "%s",
                  "threadId": "t-root",
                  "snippet": "root-attachment",
                  "internalDate": "%d",
                  "payload": {
                    "partId": "%s",
                    "mimeType": "application/pdf",
                    "filename": "root.pdf",
                    "headers": [
                      {"name": "Subject", "value": "Root attachment"},
                      {"name": "From", "value": "sender4@example.com"},
                      {"name": "To", "value": "d@example.com"}
                    ],
                    "body": {"size": 7, "attachmentId": "att-root"}
                  }
                }
                """.formatted(messageId, INTERNAL_DATE_MS, partIdValue);
    }

    private static String attachmentMessageJson() {
        return """
                {
                  "id": "m3",
                  "threadId": "t3",
                  "payload": {
                    "mimeType": "multipart/mixed",
                    "parts": [
                      {"partId": "0", "mimeType": "text/plain",
                       "body": {"size": 5, "data": "%s"}},
                      {"partId": "1", "mimeType": "multipart/mixed", "parts": [
                        {"partId": "1.1", "mimeType": "application/pdf",
                         "filename": "file.pdf",
                         "body": {"size": 5, "attachmentId": "att-9"}}
                      ]}
                    ]
                  }
                }
                """.formatted(Base64.getUrlEncoder().withoutPadding()
                .encodeToString("hello".getBytes(StandardCharsets.UTF_8)));
    }
}
