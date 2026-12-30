package com.apphouse.mailbox.api.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.mailbox.api.dto.MailAccountPageResponse;
import com.apphouse.mailbox.api.dto.MailAccountResponse;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountPage;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class MailAccountResponseMapperTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");

    private final MailAccountResponseMapper mapper = new MailAccountResponseMapper();

    @Test
    void mapsAllPublicFieldsIncludingEmailAndDescriptionWithoutToken() {
        MailAccount account = new MailAccount(
                7L, "Team mail", "user@example.com", "Team mailbox", 3L,
                MailAccountStatus.CONNECTED, "encrypted-secret", NOW.minusSeconds(60),
                NOW.minusSeconds(30), "MAIL_ACCOUNT_EMAIL_MISMATCH", NOW, 4);

        MailAccountResponse response = mapper.toResponse(account);

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.name()).isEqualTo("Team mail");
        assertThat(response.email()).isEqualTo("user@example.com");
        assertThat(response.description()).isEqualTo("Team mailbox");
        assertThat(response.groupId()).isEqualTo(3L);
        assertThat(response.status()).isEqualTo(MailAccountStatus.CONNECTED);
        assertThat(response.connectedAt()).isEqualTo(NOW.minusSeconds(60));
        assertThat(response.lastErrorAt()).isEqualTo(NOW.minusSeconds(30));
        assertThat(response.lastErrorMessage()).isEqualTo("MAIL_ACCOUNT_EMAIL_MISMATCH");
        assertThat(response.createdAt()).isEqualTo(NOW);
        assertThat(response.version()).isEqualTo(4);
        assertThat(response.toString()).doesNotContain("encrypted-secret");
    }

    @Test
    void mapsPagePreservingMetadata() {
        MailAccount account = new MailAccount(
                1L, "Mail", "user@example.com", null, 2L, MailAccountStatus.PENDING_AUTH, null,
                null, null, null, NOW, 0);
        MailAccountPage page = new MailAccountPage(List.of(account), 1, 20, 21, 2);

        MailAccountPageResponse response = mapper.toPageResponse(page);

        assertThat(response.content()).hasSize(1);
        assertThat(response.content().get(0).email()).isEqualTo("user@example.com");
        assertThat(response.content().get(0).description()).isNull();
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(20);
        assertThat(response.totalElements()).isEqualTo(21);
        assertThat(response.totalPages()).isEqualTo(2);
    }
}
