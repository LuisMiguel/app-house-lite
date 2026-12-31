package com.apphouse.mailfilters.api.mapper;

import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailfilters.api.dto.AttachmentCriteriaDto;
import com.apphouse.mailfilters.api.dto.MailFilterAccountOptionResponse;
import com.apphouse.mailfilters.api.dto.MailFilterCriteriaDto;
import com.apphouse.mailfilters.api.dto.MailFilterExecutionPageResponse;
import com.apphouse.mailfilters.api.dto.MailFilterExecutionResponse;
import com.apphouse.mailfilters.api.dto.MailFilterLimitsResponse;
import com.apphouse.mailfilters.api.dto.MailFilterMatchMessageResponse;
import com.apphouse.mailfilters.api.dto.MailFilterMatchPageResponse;
import com.apphouse.mailfilters.api.dto.MailFilterPageResponse;
import com.apphouse.mailfilters.api.dto.MailFilterResponse;
import com.apphouse.mailfilters.api.dto.MailFilterRunPageResponse;
import com.apphouse.mailfilters.api.dto.MailFilterRunResponse;
import com.apphouse.mailfilters.api.dto.MailFilterSummaryResponse;
import com.apphouse.mailfilters.api.dto.ProcessorResponse;
import com.apphouse.mailfilters.api.dto.TextCriterionDto;
import com.apphouse.mailfilters.domain.model.AttachmentCriteria;
import com.apphouse.mailfilters.domain.model.InvalidFilterCriteriaException;
import com.apphouse.mailfilters.domain.model.InvalidProcessorPasswordChangeException;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterAccountOption;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionPage;
import com.apphouse.mailfilters.domain.model.MailFilterExecutionView;
import com.apphouse.mailfilters.domain.model.MailFilterLimits;
import com.apphouse.mailfilters.domain.model.MailFilterRun;
import com.apphouse.mailfilters.domain.model.MailFilterRunPage;
import com.apphouse.mailfilters.domain.model.MailFilterSummary;
import com.apphouse.mailfilters.domain.model.MailFilterView;
import com.apphouse.mailfilters.domain.model.MailFilterViewPage;
import com.apphouse.mailfilters.domain.model.MailMatchPage;
import com.apphouse.mailfilters.domain.model.ProcessorPassword;
import com.apphouse.mailfilters.domain.model.ProcessorPasswordChange;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Traduce entre DTOs de la API y modelos de dominio del módulo de filtros de correo. Java con
 * constructor sin estado; no expone identificadores internos de Gmail.
 */
@Component
public class MailFilterApiMapper {

    public MailFilterCriteria toCriteria(MailFilterCriteriaDto dto) {
        if (dto == null) {
            throw new InvalidFilterCriteriaException("Mail filter criteria must not be null");
        }
        return new MailFilterCriteria(
                toTextCriterion(dto.sender()),
                toTextCriterion(dto.subject()),
                dto.hasAttachment(),
                toAttachmentCriteria(dto.attachment()),
                dto.receivedFrom());
    }

    public ProcessorPasswordChange toCreatePasswordChange(String processorPassword) {
        if (processorPassword == null || processorPassword.isEmpty()) {
            return ProcessorPasswordChange.KEEP;
        }
        return ProcessorPasswordChange.replace(new ProcessorPassword(processorPassword));
    }

    public ProcessorPasswordChange toUpdatePasswordChange(
            String processorPassword, Boolean clearProcessorPassword) {
        boolean clear = Boolean.TRUE.equals(clearProcessorPassword);
        boolean hasPassword = processorPassword != null && !processorPassword.isEmpty();
        if (clear && hasPassword) {
            throw new InvalidProcessorPasswordChangeException(
                    "Cannot clear and replace the processor password at the same time");
        }
        if (clear) {
            return ProcessorPasswordChange.CLEAR;
        }
        if (!hasPassword) {
            return ProcessorPasswordChange.KEEP;
        }
        return ProcessorPasswordChange.replace(new ProcessorPassword(processorPassword));
    }

    public MailFilterResponse toResponse(MailFilterView view) {
        MailFilter filter = view.filter();
        return new MailFilterResponse(
                filter.id(),
                filter.name(),
                filter.description(),
                filter.accountId(),
                view.groupId(),
                toDto(filter.criteria()),
                filter.processorCode(),
                filter.hasProcessorPassword(),
                filter.periodicityMinutes(),
                filter.active(),
                filter.createdAt(),
                filter.version());
    }

    public MailFilterPageResponse toPageResponse(MailFilterViewPage page) {
        List<MailFilterResponse> content = page.content().stream()
                .map(this::toResponse)
                .toList();
        return new MailFilterPageResponse(
                content, page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    public MailFilterMatchPageResponse toMatchPageResponse(MailMatchPage page) {
        List<MailFilterMatchMessageResponse> content = page.content().stream()
                .map(this::toMatchMessageResponse)
                .toList();
        return new MailFilterMatchPageResponse(
                content, page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    public List<ProcessorResponse> toProcessorResponses(List<String> codes) {
        return codes.stream().map(ProcessorResponse::new).toList();
    }

    public List<MailFilterAccountOptionResponse> toAccountOptionResponses(
            List<MailFilterAccountOption> options) {
        return options.stream()
                .map(option -> new MailFilterAccountOptionResponse(
                        option.id(),
                        option.name(),
                        option.groupId(),
                        option.groupName()))
                .toList();
    }

    public MailFilterLimitsResponse toLimitsResponse(MailFilterLimits limits) {
        return new MailFilterLimitsResponse(
                limits.minPeriodicityMinutes(), limits.regexMaxLength());
    }

    public MailFilterRunResponse toRunResponse(MailFilterRun run) {
        return new MailFilterRunResponse(
                run.id(),
                run.filterId(),
                run.startedAt(),
                run.finishedAt(),
                run.trigger(),
                run.actorId(),
                run.processedCount(),
                run.errorCount(),
                run.result());
    }

    public MailFilterRunPageResponse toRunPageResponse(MailFilterRunPage page) {
        List<MailFilterRunResponse> content = page.content().stream()
                .map(this::toRunResponse)
                .toList();
        return new MailFilterRunPageResponse(
                content, page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    public MailFilterExecutionResponse toExecutionResponse(
            Long filterId, MailFilterExecutionView view) {
        return new MailFilterExecutionResponse(
                filterId,
                view.messageId(),
                view.status(),
                view.attempts(),
                view.lastError(),
                view.lastAttemptAt(),
                view.nextAttemptAt(),
                view.processedAt(),
                view.subject(),
                view.sender(),
                view.receivedAt());
    }

    public MailFilterExecutionPageResponse toExecutionPageResponse(
            Long filterId, MailFilterExecutionPage page) {
        List<MailFilterExecutionResponse> content = page.content().stream()
                .map(view -> toExecutionResponse(filterId, view))
                .toList();
        return new MailFilterExecutionPageResponse(
                content, page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    public MailFilterSummaryResponse toSummaryResponse(MailFilterSummary summary) {
        return new MailFilterSummaryResponse(
                summary.lastRunAt(),
                summary.running(),
                summary.pending(),
                summary.processed(),
                summary.error(),
                summary.failed());
    }

    private MailFilterMatchMessageResponse toMatchMessageResponse(MailMessageRecord message) {
        return new MailFilterMatchMessageResponse(
                message.id(),
                message.accountId(),
                message.threadId(),
                message.sender(),
                message.recipients(),
                message.subject(),
                message.receivedAt(),
                message.readAt(),
                message.hasAttachments(),
                message.snippet());
    }

    private static TextCriterion toTextCriterion(TextCriterionDto dto) {
        if (dto == null) {
            return null;
        }
        return new TextCriterion(dto.mode(), dto.value());
    }

    private static AttachmentCriteria toAttachmentCriteria(AttachmentCriteriaDto dto) {
        if (dto == null) {
            return null;
        }
        return new AttachmentCriteria(
                toTextCriterion(dto.filename()),
                toTextCriterion(dto.mimeType()));
    }

    private static MailFilterCriteriaDto toDto(MailFilterCriteria criteria) {
        return new MailFilterCriteriaDto(
                toDto(criteria.sender()),
                toDto(criteria.subject()),
                criteria.hasAttachment(),
                toDto(criteria.attachment()),
                criteria.receivedFrom());
    }

    private static AttachmentCriteriaDto toDto(AttachmentCriteria attachment) {
        if (attachment == null) {
            return null;
        }
        return new AttachmentCriteriaDto(
                toDto(attachment.filename()),
                toDto(attachment.mimeType()));
    }

    private static TextCriterionDto toDto(TextCriterion criterion) {
        if (criterion == null) {
            return null;
        }
        return new TextCriterionDto(criterion.mode(), criterion.value());
    }
}
