package com.apphouse.mailfilters.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.apphouse.mailbox.domain.port.in.MailAttachmentDownloadUseCase;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.MailAttachmentLockPort;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.application.service.MailAttachmentAutoDownloadService;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.service.MailMatcher;
import com.apphouse.mailfilters.infrastructure.scheduler.MailAttachmentDownloadScheduler;
import org.junit.jupiter.api.Test;

class MailFiltersAttachmentConfigurationTest {

    private final MailFiltersConfiguration configuration = new MailFiltersConfiguration();

    @Test
    void wiresAttachmentAutoDownloadUseCaseAndScheduler() {
        MailAttachmentDownloadUseCase downloadUseCase =
                mock(MailAttachmentDownloadUseCase.class);
        var autoDownload = configuration.mailAttachmentAutoDownloadUseCase(
                mock(MailAccountRepository.class),
                mock(MailFilterRepository.class),
                mock(MailMatcher.class),
                mock(MailMessageRepository.class),
                mock(MailAttachmentLockPort.class),
                downloadUseCase);
        assertThat(autoDownload).isInstanceOf(MailAttachmentAutoDownloadService.class);
        assertThat(configuration.mailAttachmentDownloadScheduler(autoDownload))
                .isInstanceOf(MailAttachmentDownloadScheduler.class);
    }
}
