package com.apphouse.mailfilters.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailfilters.api.dto.MailFilterExecutionPageResponse;
import com.apphouse.mailfilters.api.dto.MailFilterRunPageResponse;
import com.apphouse.mailfilters.api.dto.MailFilterRunResponse;
import com.apphouse.mailfilters.api.dto.MailFilterSummaryResponse;
import com.apphouse.mailfilters.api.mapper.MailFilterApiMapper;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionNotFoundException;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionPage;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionStatus;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionView;
import com.apphouse.mailfilters.domain.model.MailFilterNotFoundException;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunInProgressException;
import com.apphouse.mailfilters.domain.model.MailFilterRunPage;
import com.apphouse.mailfilters.domain.model.MailFilterRunResult;
import com.apphouse.mailfilters.domain.model.MailFilterRunTrigger;
import com.apphouse.mailfilters.domain.model.MailFilterSummary;
import com.apphouse.mailfilters.domain.port.in.MailFilterExecutionUseCase;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;

class MailFilterExecutionControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final String ACTOR = "admin@example.com";

    private final MailFilterExecutionUseCase useCase = mock(MailFilterExecutionUseCase.class);
    private final MailFilterApiMapper mapper = new MailFilterApiMapper();
    private final MailFilterExecutionController controller =
            new MailFilterExecutionController(useCase, mapper);
    private final Authentication authentication = authentication(ACTOR);

    @Test
    void runAndReprocessEndpointsMapRuns() {
        MailFilterRun run = new MailFilterRun(
                500L, 1L, NOW, null, MailFilterRunTrigger.MANUAL, 7L, 0, 0, null);
        given(useCase.startManualRun(ACTOR, 1L)).willReturn(run);
        given(useCase.reprocess(ACTOR, 1L, true)).willReturn(run);
        given(useCase.reprocessMessage(ACTOR, 1L, 50L)).willReturn(run);

        MailFilterRunResponse runResponse = controller.run(1L, authentication);
        MailFilterRunResponse reprocessResponse =
                controller.reprocess(1L, true, authentication);
        MailFilterRunResponse singleResponse =
                controller.reprocessMessage(1L, 50L, authentication);

        for (MailFilterRunResponse response :
                List.of(runResponse, reprocessResponse, singleResponse)) {
            assertThat(response.id()).isEqualTo(500L);
            assertThat(response.filterId()).isEqualTo(1L);
            assertThat(response.startedAt()).isEqualTo(NOW);
            assertThat(response.finishedAt()).isNull();
            assertThat(response.trigger()).isEqualTo(MailFilterRunTrigger.MANUAL);
            assertThat(response.actorId()).isEqualTo(7L);
            assertThat(response.processedCount()).isZero();
            assertThat(response.errorCount()).isZero();
            assertThat(response.result()).isNull();
        }
        verify(useCase).startManualRun(ACTOR, 1L);
        verify(useCase).reprocess(ACTOR, 1L, true);
        verify(useCase).reprocessMessage(ACTOR, 1L, 50L);
    }

    @Test
    void listExecutionsParsesStatusAndMapsPageWithFilterId() {
        MailFilterExecutionView view = new MailFilterExecutionView(
                50L, MailFilterExecutionStatus.PROCESSED, 2, null, NOW, null, NOW,
                "Asunto", "sender@example.com", NOW.minusSeconds(60));
        MailFilterExecutionPage page =
                new MailFilterExecutionPage(List.of(view), 1, 10, 1, 1);
        given(useCase.listExecutions(ACTOR, 1L, MailFilterExecutionStatus.PROCESSED, 1, 10))
                .willReturn(page);

        MailFilterExecutionPageResponse response =
                controller.listExecutions(1L, "PROCESSED", 1, 10, authentication);

        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(10);
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.totalPages()).isEqualTo(1);
        assertThat(response.content()).hasSize(1);
        var item = response.content().get(0);
        assertThat(item.filterId()).isEqualTo(1L);
        assertThat(item.messageId()).isEqualTo(50L);
        assertThat(item.status()).isEqualTo(MailFilterExecutionStatus.PROCESSED);
        assertThat(item.attempts()).isEqualTo(2);
        assertThat(item.processedAt()).isEqualTo(NOW);
        assertThat(item.subject()).isEqualTo("Asunto");
        assertThat(item.sender()).isEqualTo("sender@example.com");
        assertThat(item.receivedAt()).isEqualTo(NOW.minusSeconds(60));

        given(useCase.listExecutions(ACTOR, 1L, null, 0, 20))
                .willReturn(new MailFilterExecutionPage(List.of(), 0, 20, 0, 0));
        assertThat(controller.listExecutions(1L, null, 0, 20, authentication).content())
                .isEmpty();
    }

    @Test
    void listRunsAndSummaryMapDomainModels() {
        MailFilterRun finished = new MailFilterRun(
                500L, 1L, NOW.minusSeconds(60), NOW, MailFilterRunTrigger.SCHEDULED, null,
                5, 1, MailFilterRunResult.PARTIAL);
        given(useCase.listRuns(ACTOR, 1L, 0, 20)).willReturn(
                new MailFilterRunPage(List.of(finished), 0, 20, 1, 1));
        MailFilterSummary summary = new MailFilterSummary(
                NOW.minusSeconds(60), true, 2L, 5L, 1L, 3L);
        given(useCase.summary(ACTOR, 1L)).willReturn(summary);

        MailFilterRunPageResponse runs = controller.listRuns(1L, 0, 20, authentication);
        MailFilterSummaryResponse summaryResponse = controller.summary(1L, authentication);

        assertThat(runs.content()).hasSize(1);
        assertThat(runs.content().get(0).id()).isEqualTo(500L);
        assertThat(runs.content().get(0).finishedAt()).isEqualTo(NOW);
        assertThat(runs.content().get(0).result()).isEqualTo(MailFilterRunResult.PARTIAL);
        assertThat(runs.content().get(0).processedCount()).isEqualTo(5);
        assertThat(runs.content().get(0).errorCount()).isEqualTo(1);
        assertThat(summaryResponse.lastRunAt()).isEqualTo(NOW.minusSeconds(60));
        assertThat(summaryResponse.running()).isTrue();
        assertThat(summaryResponse.pending()).isEqualTo(2);
        assertThat(summaryResponse.processed()).isEqualTo(5);
        assertThat(summaryResponse.error()).isEqualTo(1);
        assertThat(summaryResponse.failed()).isEqualTo(3);
    }

    @Test
    void translatesDomainAndAuthorizationExceptions() {
        assertTranslated(new AuthenticationRequiredException("auth"),
                InsufficientAuthenticationException.class, null);
        assertTranslated(new ModuleInaccessibleException("module"),
                ApiException.class, ErrorCode.RESOURCE_NOT_FOUND);
        assertTranslated(new ScopeViolationException("scope"),
                ApiException.class, ErrorCode.RESOURCE_NOT_FOUND);
        assertTranslated(new MailFilterNotFoundException("filter"),
                ApiException.class, ErrorCode.RESOURCE_NOT_FOUND);
        assertTranslated(new MailAccountNotFoundException("account"),
                ApiException.class, ErrorCode.RESOURCE_NOT_FOUND);
        assertTranslated(new MailFilterExecutionNotFoundException("execution"),
                ApiException.class, ErrorCode.RESOURCE_NOT_FOUND);
        assertTranslated(new WriteOperationForbiddenException("write"),
                AccessDeniedException.class, null);
        assertTranslated(new MailFilterRunInProgressException("running"),
                ApiException.class, ErrorCode.FILTER_RUN_IN_PROGRESS);
        assertTranslated(new IllegalStateException("unexpected"),
                IllegalStateException.class, null);
    }

    private void assertTranslated(
            RuntimeException source, Class<? extends RuntimeException> type, ErrorCode code) {
        MailFilterExecutionUseCase failing = mock(MailFilterExecutionUseCase.class);
        given(failing.startManualRun(any(), any())).willThrow(source);
        MailFilterExecutionController failingController =
                new MailFilterExecutionController(failing, mapper);

        Throwable thrown = catchThrowable(() -> failingController.run(1L, authentication));

        assertThat(thrown).isInstanceOf(type);
        if (code != null) {
            assertThat(((ApiException) thrown).errorCode()).isEqualTo(code);
        }
    }

    private static Authentication authentication(String name) {
        Authentication authentication = mock(Authentication.class);
        given(authentication.getName()).willReturn(name);
        return authentication;
    }
}
