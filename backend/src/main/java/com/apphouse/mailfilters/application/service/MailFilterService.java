package com.apphouse.mailfilters.application.service;

import com.apphouse.audit.domain.model.AuditActions;
import com.apphouse.audit.domain.model.AuditEntityTypes;
import com.apphouse.audit.domain.model.AuditEvent;
import com.apphouse.audit.domain.port.out.AuditLogRecorder;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.mailbox.domain.model.MailAccount;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailbox.domain.model.MailAccountStatus;
import com.apphouse.mailbox.domain.port.out.MailAccountRepository;
import com.apphouse.mailbox.domain.port.out.TokenCipher;
import com.apphouse.mailfilters.domain.model.AttachmentCriteria;
import com.apphouse.mailfilters.domain.model.CreateMailFilterCommand;
import com.apphouse.mailfilters.domain.model.InvalidFilterCriteriaException;
import com.apphouse.mailfilters.domain.model.InvalidPeriodicityException;
import com.apphouse.mailfilters.domain.model.InvalidRegexException;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterAccountDisabledException;
import com.apphouse.mailfilters.domain.model.MailFilterAccountOption;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterLimits;
import com.apphouse.mailfilters.domain.model.MailFilterNameDuplicatedException;
import com.apphouse.mailfilters.domain.model.MailFilterNotFoundException;
import com.apphouse.mailfilters.domain.model.MailFilterPage;
import com.apphouse.mailfilters.domain.model.MailFilterQuery;
import com.apphouse.mailfilters.domain.model.MailFilterSettings;
import com.apphouse.mailfilters.domain.model.MailFilterView;
import com.apphouse.mailfilters.domain.model.MailFilterViewPage;
import com.apphouse.mailfilters.domain.model.MailMatchPage;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.ProcessorNotFoundException;
import com.apphouse.mailfilters.domain.model.ProcessorPassword;
import com.apphouse.mailfilters.domain.model.ProcessorPasswordChange;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import com.apphouse.mailfilters.domain.model.UpdateMailFilterCommand;
import com.apphouse.mailfilters.domain.port.in.MailFilterUseCase;
import com.apphouse.mailfilters.domain.port.out.GroupNameLookup;
import com.apphouse.mailfilters.domain.port.out.MailFilterHistoryPort;
import com.apphouse.mailfilters.domain.port.out.MailFilterRepository;
import com.apphouse.mailfilters.domain.processor.MailProcessorCatalog;
import com.apphouse.mailfilters.domain.service.MailMatcher;
import com.apphouse.modules.domain.model.DeclaredModule;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Caso de uso de filtros de correo. Java puro: delega autorización/alcance en el motor
 * transversal, valida criterios, regex acotada, procesador y periodicidad, persiste y audita sin
 * incluir nunca contenido de correos. Precedencia: sesión (401) → módulo (404) → alcance (404) →
 * escritura (403) → reglas de negocio.
 */
public class MailFilterService implements MailFilterUseCase {

    private static final Logger log = LoggerFactory.getLogger(MailFilterService.class);

    private final MailFilterRepository mailFilterRepository;
    private final MailFilterHistoryPort mailFilterHistoryPort;
    private final MailAccountRepository mailAccountRepository;
    private final GroupNameLookup groupNameLookup;
    private final MailMatcher mailMatcher;
    private final MailProcessorCatalog processorCatalog;
    private final MailFilterSettings settings;
    private final AuthorizationUseCase authorization;
    private final AuditLogRecorder auditLogRecorder;
    private final TokenCipher tokenCipher;
    private final Clock clock;

    public MailFilterService(
            MailFilterRepository mailFilterRepository,
            MailFilterHistoryPort mailFilterHistoryPort,
            MailAccountRepository mailAccountRepository,
            GroupNameLookup groupNameLookup,
            MailMatcher mailMatcher,
            MailProcessorCatalog processorCatalog,
            MailFilterSettings settings,
            AuthorizationUseCase authorization,
            AuditLogRecorder auditLogRecorder,
            TokenCipher tokenCipher,
            Clock clock) {
        this.mailFilterRepository = mailFilterRepository;
        this.mailFilterHistoryPort = mailFilterHistoryPort;
        this.mailAccountRepository = mailAccountRepository;
        this.groupNameLookup = groupNameLookup;
        this.mailMatcher = mailMatcher;
        this.processorCatalog = processorCatalog;
        this.settings = settings;
        this.authorization = authorization;
        this.auditLogRecorder = auditLogRecorder;
        this.tokenCipher = tokenCipher;
        this.clock = clock;
    }

    @Override
    public MailFilterView createFilter(String actorEmail, CreateMailFilterCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("Create mail filter command is required");
        }
        AuthorizationContext context = authorizeModule(actorEmail);
        MailAccount account = requireAccount(command.accountId());
        authorization.requireElementInScope(context, account.groupId());
        authorization.requireWrite(context);
        validateCriteriaRegex(command.criteria());
        validateProcessor(command.processorCode());
        validatePeriodicity(command.periodicityMinutes());
        if (mailFilterRepository.existsVisibleName(account.id(), command.name(), null)) {
            throw new MailFilterNameDuplicatedException(
                    "A mail filter with this name already exists for the account");
        }
        String processorPasswordEncrypted = encryptedPasswordForCreate(
                command.processorPasswordChange());
        MailFilter filter = MailFilter.create(
                account.id(),
                command.name(),
                command.description(),
                command.criteria(),
                command.processorCode(),
                command.periodicityMinutes(),
                clock.instant(),
                processorPasswordEncrypted);
        MailFilter saved = mailFilterRepository.save(filter);
        recordAudit(
                context.actor().id(),
                AuditActions.MAIL_FILTER_CREATED,
                saved.id(),
                account.groupId(),
                null,
                snapshot(saved),
                clock.instant());
        return new MailFilterView(saved, account.groupId());
    }

    @Override
    public MailFilterViewPage listFilters(String actorEmail, MailFilterQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("Mail filter query is required");
        }
        AuthorizationContext context = authorizeModule(actorEmail);
        authorization.requireScopeAvailable(context);
        MailFilterPage page =
                mailFilterRepository.findVisiblePage(context.scope().visibleGroupIds(), query);
        Map<Long, Long> groupIdsByAccount = new HashMap<>();
        List<MailFilterView> content = page.content().stream()
                .map(filter -> {
                    Long groupId = groupIdsByAccount.computeIfAbsent(
                            filter.accountId(), accountId -> requireAccount(accountId).groupId());
                    return new MailFilterView(filter, groupId);
                })
                .toList();
        return new MailFilterViewPage(
                content, page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    @Override
    public MailFilterView getFilter(String actorEmail, Long id) {
        AuthorizationContext context = authorizeModule(actorEmail);
        MailFilter filter = requireFilter(id);
        MailAccount account = requireAccount(filter.accountId());
        authorization.requireElementInScope(context, account.groupId());
        return new MailFilterView(filter, account.groupId());
    }

    @Override
    public MailFilterView updateFilter(
            String actorEmail, Long id, UpdateMailFilterCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("Update mail filter command is required");
        }
        AuthorizationContext context = authorizeModule(actorEmail);
        MailFilter target = requireFilter(id);
        MailAccount currentAccount = requireAccount(target.accountId());
        authorization.requireElementInScope(context, currentAccount.groupId());
        MailAccount targetAccount = currentAccount;
        if (!Objects.equals(command.accountId(), target.accountId())) {
            targetAccount = requireAccount(command.accountId());
            authorization.requireElementInScope(context, targetAccount.groupId());
        }
        authorization.requireWrite(context);
        validateCriteriaRegex(command.criteria());
        validateProcessor(command.processorCode());
        validatePeriodicity(command.periodicityMinutes());
        if (mailFilterRepository.existsVisibleName(
                targetAccount.id(), command.name(), target.id())) {
            throw new MailFilterNameDuplicatedException(
                    "A mail filter with this name already exists for the account");
        }
        String processorPasswordEncrypted = encryptedPasswordForUpdate(
                target.processorPasswordEncrypted(),
                command.processorPasswordChange());
        MailFilter updated = target.withDetails(
                command.name(),
                command.description(),
                targetAccount.id(),
                command.criteria(),
                command.processorCode(),
                command.periodicityMinutes(),
                command.version(),
                processorPasswordEncrypted);
        MailFilter saved = mailFilterRepository.save(updated);
        recordAudit(
                context.actor().id(),
                AuditActions.MAIL_FILTER_UPDATED,
                saved.id(),
                targetAccount.groupId(),
                snapshot(target),
                snapshot(saved),
                clock.instant());
        return new MailFilterView(saved, targetAccount.groupId());
    }

    @Override
    public MailFilterView activateFilter(String actorEmail, Long id) {
        AuthorizationContext context = authorizeModule(actorEmail);
        MailFilter target = requireFilter(id);
        MailAccount account = requireAccount(target.accountId());
        authorization.requireElementInScope(context, account.groupId());
        authorization.requireWrite(context);
        if (account.status() == MailAccountStatus.DISABLED) {
            throw new MailFilterAccountDisabledException(
                    "Mail filter account is disabled: " + account.id());
        }
        if (target.active()) {
            return new MailFilterView(target, account.groupId());
        }
        MailFilter saved = mailFilterRepository.save(target.activate());
        recordAudit(
                context.actor().id(),
                AuditActions.MAIL_FILTER_ACTIVATED,
                saved.id(),
                account.groupId(),
                snapshot(target),
                snapshot(saved),
                clock.instant());
        return new MailFilterView(saved, account.groupId());
    }

    @Override
    public MailFilterView deactivateFilter(String actorEmail, Long id) {
        AuthorizationContext context = authorizeModule(actorEmail);
        MailFilter target = requireFilter(id);
        MailAccount account = requireAccount(target.accountId());
        authorization.requireElementInScope(context, account.groupId());
        authorization.requireWrite(context);
        if (!target.active()) {
            return new MailFilterView(target, account.groupId());
        }
        MailFilter saved = mailFilterRepository.save(target.deactivate());
        recordAudit(
                context.actor().id(),
                AuditActions.MAIL_FILTER_DEACTIVATED,
                saved.id(),
                account.groupId(),
                snapshot(target),
                snapshot(saved),
                clock.instant());
        return new MailFilterView(saved, account.groupId());
    }

    @Override
    public void deleteFilter(String actorEmail, Long id) {
        AuthorizationContext context = authorizeModule(actorEmail);
        MailFilter target = requireFilter(id);
        MailAccount account = requireAccount(target.accountId());
        authorization.requireElementInScope(context, account.groupId());
        authorization.requireWrite(context);
        if (mailFilterHistoryPort.hasProcessingHistory(target.id())) {
            mailFilterRepository.save(target.markDeleted());
            recordAudit(
                    context.actor().id(),
                    AuditActions.MAIL_FILTER_DELETED,
                    target.id(),
                    account.groupId(),
                    snapshot(target),
                    values("deleted", true, "active", false),
                    clock.instant());
        } else {
            mailFilterRepository.deleteById(target.id());
            recordAudit(
                    context.actor().id(),
                    AuditActions.MAIL_FILTER_DELETED,
                    target.id(),
                    account.groupId(),
                    snapshot(target),
                    null,
                    clock.instant());
        }
    }

    @Override
    public MailMatchPage findMatches(String actorEmail, Long id, int page, int size) {
        AuthorizationContext context = authorizeModule(actorEmail);
        MailFilter filter = requireFilter(id);
        MailAccount account = requireAccount(filter.accountId());
        authorization.requireElementInScope(context, account.groupId());
        return mailMatcher.findMatches(filter, page, size);
    }

    @Override
    public List<String> listProcessors(String actorEmail) {
        authorizeModule(actorEmail);
        return processorCatalog.codes();
    }

    @Override
    public List<MailFilterAccountOption> listAccountOptions(String actorEmail) {
        AuthorizationContext context = authorizeModule(actorEmail);
        authorization.requireScopeAvailable(context);
        List<MailAccount> accounts = mailAccountRepository.findVisibleByGroupIds(
                context.scope().visibleGroupIds());
        if (accounts.isEmpty()) {
            return List.of();
        }
        Set<Long> groupIds = accounts.stream()
                .map(MailAccount::groupId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, String> groupNames = groupNameLookup.findNamesByIds(groupIds);
        return accounts.stream()
                .sorted(Comparator.comparing(MailAccount::id))
                .map(account -> new MailFilterAccountOption(
                        account.id(),
                        account.name(),
                        account.groupId(),
                        groupNames.get(account.groupId())))
                .toList();
    }

    @Override
    public MailFilterLimits getLimits(String actorEmail) {
        AuthorizationContext context = authorizeModule(actorEmail);
        authorization.requireScopeAvailable(context);
        return new MailFilterLimits(
                settings.minPeriodicityMinutes(), settings.regexMaxLength());
    }

    private AuthorizationContext authorizeModule(String actorEmail) {
        return authorization.authorizeModule(actorEmail, DeclaredModule.MAIL_FILTERS.code());
    }

    private MailFilter requireFilter(Long id) {
        if (id == null) {
            throw new MailFilterNotFoundException("Mail filter id is required");
        }
        return mailFilterRepository.findActiveById(id)
                .orElseThrow(() -> new MailFilterNotFoundException(
                        "Mail filter not found: " + id));
    }

    private MailAccount requireAccount(Long accountId) {
        if (accountId == null) {
            throw new MailAccountNotFoundException("Mail account id is required");
        }
        return mailAccountRepository.findById(accountId)
                .orElseThrow(() -> new MailAccountNotFoundException(
                        "Mail account not found: " + accountId));
    }

    private void validateCriteriaRegex(MailFilterCriteria criteria) {
        if (criteria == null) {
            throw new InvalidFilterCriteriaException("Mail filter criteria must not be null");
        }
        TextCriterion subject = criteria.subject();
        if (subject == null || subject.mode() != MatchMode.REGEX) {
            return;
        }
        String pattern = subject.value();
        if (pattern.length() > settings.regexMaxLength()) {
            throw new InvalidRegexException(
                    "Subject regular expression exceeds maximum length of "
                            + settings.regexMaxLength());
        }
        try {
            Pattern.compile(pattern);
        } catch (PatternSyntaxException ex) {
            throw new InvalidRegexException("Subject regular expression is invalid");
        }
    }

    private void validateProcessor(String processorCode) {
        if (!processorCatalog.contains(processorCode)) {
            throw new ProcessorNotFoundException(
                    "Mail processor not found in catalog: " + processorCode);
        }
    }

    private void validatePeriodicity(int periodicityMinutes) {
        if (periodicityMinutes < settings.minPeriodicityMinutes()) {
            throw new InvalidPeriodicityException(
                    "Mail filter periodicityMinutes must be at least "
                            + settings.minPeriodicityMinutes());
        }
    }

    private String encryptedPasswordForCreate(ProcessorPasswordChange change) {
        if (change instanceof ProcessorPasswordChange.Replace replace) {
            return encryptPassword(replace.password());
        }
        return null;
    }

    private String encryptedPasswordForUpdate(
            String currentEncrypted, ProcessorPasswordChange change) {
        if (change instanceof ProcessorPasswordChange.Clear) {
            return null;
        }
        if (change instanceof ProcessorPasswordChange.Replace replace) {
            return encryptPassword(replace.password());
        }
        return currentEncrypted;
    }

    private String encryptPassword(ProcessorPassword password) {
        try {
            return tokenCipher.encrypt(password.reveal());
        } catch (RuntimeException ex) {
            log.error(
                    "Mail filter processor password encryption failed cause={}",
                    ex.getClass().getSimpleName());
            throw ex;
        }
    }

    private void recordAudit(
            Long actorId,
            String action,
            Long entityId,
            Long groupId,
            Map<String, Object> previousValue,
            Map<String, Object> newValue,
            Instant occurredAt) {
        try {
            auditLogRecorder.record(new AuditEvent(
                    actorId,
                    action,
                    AuditEntityTypes.MAIL_FILTER,
                    entityId,
                    groupId,
                    previousValue,
                    newValue,
                    occurredAt));
        } catch (RuntimeException ignored) {
            // Un fallo de auditoría nunca altera la operación administrativa.
        }
    }

    private static Map<String, Object> snapshot(MailFilter filter) {
        return values(
                "name", filter.name(),
                "accountId", filter.accountId(),
                "processorCode", filter.processorCode(),
                "hasProcessorPassword", filter.hasProcessorPassword(),
                "periodicityMinutes", filter.periodicityMinutes(),
                "active", filter.active(),
                "criteria", criteriaValue(filter.criteria()));
    }

    private static Map<String, Object> criteriaValue(MailFilterCriteria criteria) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (criteria.sender() != null) {
            map.put("sender", criterionValue(criteria.sender()));
        }
        if (criteria.subject() != null) {
            map.put("subject", criterionValue(criteria.subject()));
        }
        if (criteria.hasAttachment() != null) {
            map.put("hasAttachment", criteria.hasAttachment());
        }
        if (criteria.attachment() != null) {
            map.put("attachment", attachmentValue(criteria.attachment()));
        }
        if (criteria.receivedFrom() != null) {
            map.put("receivedFrom", criteria.receivedFrom().toString());
        }
        return map;
    }

    private static Map<String, Object> attachmentValue(AttachmentCriteria attachment) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (attachment.filename() != null) {
            map.put("filename", criterionValue(attachment.filename()));
        }
        if (attachment.mimeType() != null) {
            map.put("mimeType", criterionValue(attachment.mimeType()));
        }
        return map;
    }

    private static Map<String, Object> criterionValue(TextCriterion criterion) {
        return values("mode", criterion.mode().name(), "value", criterion.value());
    }

    private static Map<String, Object> values(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
