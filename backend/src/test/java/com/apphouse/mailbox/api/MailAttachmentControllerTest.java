package com.apphouse.mailbox.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.mailbox.api.mapper.MailAttachmentResponseMapper;
import com.apphouse.mailbox.domain.model.MailAccountNotAvailableException;
import com.apphouse.mailbox.domain.model.MailAttachmentContent;
import com.apphouse.mailbox.domain.model.MailAttachmentDownloadException;
import com.apphouse.mailbox.domain.model.MailAttachmentDownloadTimeoutException;
import com.apphouse.mailbox.domain.model.MailAttachmentNotFoundException;
import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;

class MailAttachmentControllerTest {

    private final MailAttachmentDownloadUseCase useCase =
            mock(MailAttachmentDownloadUseCase.class);
    private final MailAttachmentResponseMapper mapper = new MailAttachmentResponseMapper();
    private final MailAttachmentController controller = new MailAttachmentController(useCase, mapper);
    private final Authentication authentication = mock(Authentication.class);

    @Test
    void returnsBinaryResponseFromUseCase() {
        byte[] bytes = "data".getBytes(StandardCharsets.UTF_8);
        given(authentication.getName()).willReturn("admin@example.com");
        given(useCase.downloadForUser("admin@example.com", 21L))
                .willReturn(new MailAttachmentContent(
                        21L, "file.pdf", "application/pdf", bytes, bytes.length));

        ResponseEntity<byte[]> response = controller.downloadAttachment(21L, authentication);

        assertThat(response.getBody()).isEqualTo(bytes);
        assertThat(response.getHeaders().getContentType().toString())
                .isEqualTo("application/pdf");
        verify(useCase).downloadForUser("admin@example.com", 21L);
    }

    @Test
    void rejectsMissingAuthentication() {
        assertThatThrownBy(() -> controller.downloadAttachment(21L, null))
                .isInstanceOf(InsufficientAuthenticationException.class);
    }

    @Test
    void translatesDomainExceptionsToErrorCodes() {
        given(authentication.getName()).willReturn("admin@example.com");
        given(useCase.downloadForUser("admin@example.com", 21L))
                .willThrow(new AuthenticationRequiredException("no session"));
        assertThatThrownBy(() -> controller.downloadAttachment(21L, authentication))
                .isInstanceOf(InsufficientAuthenticationException.class);

        org.mockito.BDDMockito.willThrow(new ModuleInaccessibleException("no role"))
                .given(useCase).downloadForUser("admin@example.com", 21L);
        assertApiError(ErrorCode.RESOURCE_NOT_FOUND);

        org.mockito.BDDMockito.willThrow(new ScopeViolationException("out of scope"))
                .given(useCase).downloadForUser("admin@example.com", 21L);
        assertApiError(ErrorCode.RESOURCE_NOT_FOUND);

        org.mockito.BDDMockito.willThrow(new MailAttachmentNotFoundException("missing"))
                .given(useCase).downloadForUser("admin@example.com", 21L);
        assertApiError(ErrorCode.RESOURCE_NOT_FOUND);

        org.mockito.BDDMockito.willThrow(new MailAccountNotAvailableException("not connected"))
                .given(useCase).downloadForUser("admin@example.com", 21L);
        assertApiError(ErrorCode.MAIL_ACCOUNT_NOT_AVAILABLE);

        org.mockito.BDDMockito.willThrow(
                        new MailAttachmentDownloadTimeoutException("timeout"))
                .given(useCase).downloadForUser("admin@example.com", 21L);
        assertApiError(ErrorCode.ATTACHMENT_DOWNLOAD_TIMEOUT);

        org.mockito.BDDMockito.willThrow(new MailAttachmentDownloadException("internal"))
                .given(useCase).downloadForUser("admin@example.com", 21L);
        assertApiError(ErrorCode.INTERNAL_ERROR);

        IllegalStateException unexpected = new IllegalStateException("unexpected");
        org.mockito.BDDMockito.willThrow(unexpected)
                .given(useCase).downloadForUser("admin@example.com", 21L);
        assertThatThrownBy(() -> controller.downloadAttachment(21L, authentication))
                .isSameAs(unexpected);
    }

    private void assertApiError(ErrorCode expected) {
        assertThatThrownBy(() -> controller.downloadAttachment(21L, authentication))
                .isInstanceOfSatisfying(ApiException.class, ex ->
                        assertThat(ex.errorCode()).isEqualTo(expected));
    }
}
