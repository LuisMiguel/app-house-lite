package com.apphouse.mailbox.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeType;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageDetail;
import com.apphouse.mailbox.domain.model.MailMessageFilter;
import com.apphouse.mailbox.domain.model.MailMessageNotFoundException;
import com.apphouse.mailbox.domain.model.MailMessagePage;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.modules.domain.model.DeclaredModule;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MailMessageServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final String ACTOR = "reader@example.com";
    private static final String MODULE = DeclaredModule.MAILBOX.code();
    private static final long ACCOUNT_ID = 7L;
    private static final long GROUP_ID = 3L;
    private static final long MESSAGE_ID = 42L;

    private static final AuthorizationContext CONTEXT = new AuthorizationContext(
            new User(1L, ACTOR, "Reader", "User", UserStatus.APPROVED, GROUP_ID, NOW, NOW, null),
            ModuleRole.READER,
            ScopeType.GROUP_SUBTREE,
            new AccessScope(Set.of(GROUP_ID), false));

    private final MailMessageRepository mailMessageRepository = mock(MailMessageRepository.class);
    private final MailAccountRepository mailAccountRepository = mock(MailAccountRepository.class);
    private final AuthorizationUseCase authorization = mock(AuthorizationUseCase.class);

    private MailMessageService service;

    @BeforeEach
    void setUp() {
        given(authorization.authorizeModule(ACTOR, MODULE)).willReturn(CONTEXT);
        given(mailAccountRepository.findById(ACCOUNT_ID)).willReturn(Optional.of(account(ACCOUNT_ID)));
        service = new MailMessageService(mailMessageRepository, mailAccountRepository, authorization);
    }

    @Test
    void listMessagesAuthorizesScopeAndDelegatesFilteredPage() {
        MailMessageFilter filter = new MailMessageFilter(
                "sender", "subject", NOW.minusSeconds(3600), NOW);
        MailMessageRecord message = message(MESSAGE_ID, ACCOUNT_ID);
        MailMessagePage expected = new MailMessagePage(List.of(message), 1, 10, 11, 2);
        given(mailMessageRepository.findPage(ACCOUNT_ID, filter, 1, 10)).willReturn(expected);

        MailMessagePage result = service.listMessages(ACTOR, ACCOUNT_ID, filter, 1, 10);

        assertThat(result).isSameAs(expected);
        verify(authorization).authorizeModule(ACTOR, MODULE);
        verify(authorization).requireScopeAvailable(CONTEXT);
        verify(authorization).requireElementInScope(CONTEXT, GROUP_ID);
        verify(mailMessageRepository).findPage(ACCOUNT_ID, filter, 1, 10);
    }

    @Test
    void listMessagesUsesEmptyFilterWhenNull() {
        MailMessagePage expected = new MailMessagePage(List.of(), 0, 20, 0, 0);
        given(mailMessageRepository.findPage(ACCOUNT_ID, MailMessageFilter.empty(), 0, 20))
                .willReturn(expected);

        MailMessagePage result = service.listMessages(ACTOR, ACCOUNT_ID, null, 0, 20);

        assertThat(result).isSameAs(expected);
        verify(mailMessageRepository).findPage(ACCOUNT_ID, MailMessageFilter.empty(), 0, 20);
    }

    @Test
    void listMessagesRejectsMissingOrOutOfScopeAccount() {
        given(mailAccountRepository.findById(ACCOUNT_ID)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.listMessages(
                ACTOR, ACCOUNT_ID, MailMessageFilter.empty(), 0, 20))
                .isInstanceOf(MailAccountNotFoundException.class)
                .hasMessageContaining(String.valueOf(ACCOUNT_ID));
        verify(mailMessageRepository, never()).findPage(anyLong(), any(), anyInt(), anyInt());

        assertThatThrownBy(() -> service.listMessages(
                ACTOR, null, MailMessageFilter.empty(), 0, 20))
                .isInstanceOf(MailAccountNotFoundException.class);
        verify(mailMessageRepository, never()).findPage(anyLong(), any(), anyInt(), anyInt());

        given(mailAccountRepository.findById(ACCOUNT_ID)).willReturn(Optional.of(account(ACCOUNT_ID)));
        doThrow(new ScopeViolationException("out of scope"))
                .when(authorization).requireElementInScope(CONTEXT, GROUP_ID);
        assertThatThrownBy(() -> service.listMessages(
                ACTOR, ACCOUNT_ID, MailMessageFilter.empty(), 0, 20))
                .isInstanceOf(ScopeViolationException.class);
        verify(mailMessageRepository, never()).findPage(anyLong(), any(), anyInt(), anyInt());
    }

    @Test
    void listMessagesEnforcesAuthorizationPrecedence() {
        given(authorization.authorizeModule(ACTOR, MODULE))
                .willThrow(new AuthenticationRequiredException("no session"));
        assertThatThrownBy(() -> service.listMessages(
                ACTOR, ACCOUNT_ID, MailMessageFilter.empty(), 0, 20))
                .isInstanceOf(AuthenticationRequiredException.class);
        verify(mailAccountRepository, never()).findById(anyLong());

        org.mockito.BDDMockito.willReturn(CONTEXT)
                .given(authorization).authorizeModule(ACTOR, MODULE);
        doThrow(new ModuleInaccessibleException("module inactive"))
                .when(authorization).requireScopeAvailable(CONTEXT);
        assertThatThrownBy(() -> service.listMessages(
                ACTOR, ACCOUNT_ID, MailMessageFilter.empty(), 0, 20))
                .isInstanceOf(ModuleInaccessibleException.class);
        verify(mailAccountRepository, never()).findById(anyLong());
    }

    @Test
    void getMessageReturnsMessageWithAttachments() {
        MailMessageRecord message = message(MESSAGE_ID, ACCOUNT_ID);
        List<MailAttachmentRecord> attachments = List.of(new MailAttachmentRecord(
                5L, MESSAGE_ID, "1.2", "att-1", "doc.pdf", "application/pdf", 42L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null));
        given(mailMessageRepository.findById(MESSAGE_ID)).willReturn(Optional.of(message));
        given(mailMessageRepository.findAttachmentsByMessageId(MESSAGE_ID)).willReturn(attachments);

        MailMessageDetail detail = service.getMessage(ACTOR, MESSAGE_ID);

        assertThat(detail.message()).isEqualTo(message);
        assertThat(detail.attachments()).containsExactlyElementsOf(attachments);
        verify(authorization).authorizeModule(ACTOR, MODULE);
        verify(authorization).requireScopeAvailable(CONTEXT);
        verify(authorization).requireElementInScope(CONTEXT, GROUP_ID);
    }

    @Test
    void getMessageReturns404ForMissingMessageMissingAccountOrNullId() {
        assertThatThrownBy(() -> service.getMessage(ACTOR, null))
                .isInstanceOf(MailMessageNotFoundException.class);
        verify(mailMessageRepository, never()).findById(anyLong());

        given(mailMessageRepository.findById(MESSAGE_ID)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.getMessage(ACTOR, MESSAGE_ID))
                .isInstanceOf(MailMessageNotFoundException.class)
                .hasMessageContaining(String.valueOf(MESSAGE_ID));

        given(mailMessageRepository.findById(MESSAGE_ID))
                .willReturn(Optional.of(message(MESSAGE_ID, ACCOUNT_ID)));
        given(mailAccountRepository.findById(ACCOUNT_ID)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.getMessage(ACTOR, MESSAGE_ID))
                .isInstanceOf(MailMessageNotFoundException.class);
        verify(mailMessageRepository, never()).findAttachmentsByMessageId(anyLong());
    }

    @Test
    void getMessageAppliesScopeOfOwningAccountAndAuthorizationPrecedence() {
        given(authorization.authorizeModule(ACTOR, MODULE))
                .willThrow(new AuthenticationRequiredException("no session"));
        assertThatThrownBy(() -> service.getMessage(ACTOR, MESSAGE_ID))
                .isInstanceOf(AuthenticationRequiredException.class);
        verify(mailMessageRepository, never()).findById(anyLong());

        org.mockito.BDDMockito.willReturn(CONTEXT)
                .given(authorization).authorizeModule(ACTOR, MODULE);
        doThrow(new ModuleInaccessibleException("module inactive"))
                .when(authorization).requireScopeAvailable(CONTEXT);
        assertThatThrownBy(() -> service.getMessage(ACTOR, MESSAGE_ID))
                .isInstanceOf(ModuleInaccessibleException.class);
        verify(mailMessageRepository, never()).findById(anyLong());

        org.mockito.BDDMockito.willReturn(CONTEXT)
                .given(authorization).authorizeModule(ACTOR, MODULE);
        org.mockito.Mockito.doNothing().when(authorization).requireScopeAvailable(CONTEXT);
        given(mailMessageRepository.findById(MESSAGE_ID))
                .willReturn(Optional.of(message(MESSAGE_ID, ACCOUNT_ID)));
        doThrow(new ScopeViolationException("out of scope"))
                .when(authorization).requireElementInScope(CONTEXT, GROUP_ID);
        assertThatThrownBy(() -> service.getMessage(ACTOR, MESSAGE_ID))
                .isInstanceOf(ScopeViolationException.class);
        verify(mailMessageRepository, never()).findAttachmentsByMessageId(anyLong());
    }

    private static MailAccount account(Long id) {
        return new MailAccount(
                id, "Mail", "user@example.com", null, GROUP_ID, MailAccountStatus.CONNECTED,
                "encrypted", NOW, null, null, NOW, 0);
    }

    private static MailMessageRecord message(Long id, Long accountId) {
        return new MailMessageRecord(
                id, accountId, "gmail-" + id, "thread-1", "sender@example.com",
                List.of("to@example.com"), "Subject", NOW.minusSeconds(60), NOW, true, "snippet");
    }
}
