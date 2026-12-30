package com.apphouse.mailfilters.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.mailbox.domain.model.MailAttachmentRecord;
import com.apphouse.mailbox.domain.model.MailAttachmentStatus;
import com.apphouse.mailbox.domain.model.MailMessageFilter;
import com.apphouse.mailbox.domain.model.MailMessagePage;
import com.apphouse.mailbox.domain.model.MailMessageRecord;
import com.apphouse.mailbox.domain.port.out.MailMessageRepository;
import com.apphouse.mailfilters.domain.model.AttachmentCriteria;
import com.apphouse.mailfilters.domain.model.MailFilter;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterSettings;
import com.apphouse.mailfilters.domain.model.MailMatchPage;
import com.apphouse.mailfilters.domain.model.MatchMode;
import com.apphouse.mailfilters.domain.model.TextCriterion;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class MailMatcherTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant D1 = Instant.parse("2026-12-20T10:00:00Z");
    private static final Instant D2 = Instant.parse("2026-12-21T10:00:00Z");
    private static final Instant D3 = Instant.parse("2026-12-22T10:00:00Z");
    private static final MailFilterSettings SETTINGS =
            new MailFilterSettings(5, 200, Duration.ofMillis(100));

    private FakeMailMessageRepository repository;
    private MailMatcher matcher;

    @BeforeEach
    void setUp() {
        repository = new FakeMailMessageRepository();
        matcher = new MailMatcher(repository, SETTINGS);
    }

    @Test
    void matchesAppliesAllCriteriaWithAndCaseInsensitiveAndInclusiveDate() {
        MailMessageRecord message = message(
                1L, 10L, D2, "Alice <ALICE@Iberdrola.es>", "Factura 2026-01", true);
        List<MailAttachmentRecord> attachments = List.of(
                attachment(100L, 1L, "Factura_Luz.pdf", "application/pdf"));
        MailFilterCriteria criteria = new MailFilterCriteria(
                new TextCriterion(MatchMode.CONTAINS, "@iberdrola.es"),
                new TextCriterion(MatchMode.REGEX, "^Factura"),
                true,
                new AttachmentCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "factura"),
                        new TextCriterion(MatchMode.EQUALS, "APPLICATION/PDF")),
                D2);
        MailFilter filter = filter(10L, 10L, criteria);

        assertThat(matcher.matches(filter, message, attachments)).isTrue();
        assertThat(matcher.matches(filter, message, attachments)).isTrue();
    }

    @Test
    void matchesEachCriterionAndRejectsMissingValuesWrongAccountAndContradictions() {
        MailMessageRecord message = message(
                1L, 10L, D2, "Alice <alice@example.com>", "Weekly Factura 2026", true);
        List<MailAttachmentRecord> attachments = List.of(
                attachment(100L, 1L, "Factura.PDF", "application/pdf"));

        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        new TextCriterion(MatchMode.EQUALS, "alice <alice@example.com>"),
                        null, null, null, null)),
                message, List.of())).isTrue();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "@EXAMPLE.COM"),
                        null, null, null, null)),
                message, List.of())).isTrue();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, new TextCriterion(MatchMode.EQUALS, "weekly factura 2026"),
                        null, null, null)),
                message, List.of())).isTrue();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, new TextCriterion(MatchMode.CONTAINS, "FACTURA"),
                        null, null, null)),
                message, List.of())).isTrue();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, null, true, null, null)),
                message, List.of())).isTrue();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, null, null, null, D2)),
                message, List.of())).isTrue();

        assertThat(matcher.matches(filter(99L, 99L, new MailFilterCriteria(
                        null, null, true, null, null)),
                message, List.of())).isFalse();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        new TextCriterion(MatchMode.EQUALS, "other"),
                        null, null, null, null)),
                message, List.of())).isFalse();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, new TextCriterion(MatchMode.REGEX, "factura"),
                        null, null, null)),
                message, List.of())).isFalse();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, new TextCriterion(MatchMode.REGEX, "2026"),
                        null, null, null)),
                message, List.of())).isTrue();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, null, false, null, null)),
                message, List.of())).isFalse();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, null, null, null, D2.plusNanos(1))),
                message, List.of())).isFalse();

        MailMessageRecord nullTexts = message(2L, 10L, D2, null, null, false);
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        new TextCriterion(MatchMode.EQUALS, "anything"),
                        null, null, null, null)),
                nullTexts, List.of())).isFalse();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, new TextCriterion(MatchMode.REGEX, "anything"),
                        null, null, null)),
                nullTexts, List.of())).isFalse();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, null, false, null, null)),
                nullTexts, List.of())).isTrue();

        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, null, null,
                        new AttachmentCriteria(
                                new TextCriterion(MatchMode.CONTAINS, "factura"), null),
                        null)),
                message, null)).isFalse();
        assertThat(matcher.matches(filter(10L, new MailFilterCriteria(
                        null, null, null,
                        new AttachmentCriteria(
                                new TextCriterion(MatchMode.CONTAINS, "factura"), null),
                        null)),
                message, attachments)).isTrue();
    }

    @Test
    void matchesAttachmentRequiresOneAttachmentSatisfyingAllPresentCriteria() {
        MailMessageRecord message = message(
                1L, 10L, D2, "sender@example.com", "Subject", true);
        AttachmentCriteria both = new AttachmentCriteria(
                new TextCriterion(MatchMode.CONTAINS, "factura"),
                new TextCriterion(MatchMode.EQUALS, "application/pdf"));
        MailFilter filter = filter(10L, new MailFilterCriteria(
                null, null, null, both, null));

        List<MailAttachmentRecord> separate = List.of(
                attachment(1L, 1L, "other.pdf", "application/pdf"),
                attachment(2L, 1L, "factura.txt", "text/plain"));
        assertThat(matcher.matches(filter, message, separate)).isFalse();

        List<MailAttachmentRecord> matching = new ArrayList<>(separate);
        matching.add(null);
        matching.add(attachment(3L, 1L, "FACTURA.pdf", "APPLICATION/PDF"));
        assertThat(matcher.matches(filter, message, matching)).isTrue();

        MailFilter filenameOnly = filter(10L, new MailFilterCriteria(
                null, null, null, new AttachmentCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "factura"), null), null));
        assertThat(matcher.matches(filenameOnly, message, separate)).isTrue();
        MailFilter mimeOnly = filter(10L, new MailFilterCriteria(
                null, null, null, new AttachmentCriteria(
                        null, new TextCriterion(MatchMode.EQUALS, "application/pdf")), null));
        assertThat(matcher.matches(mimeOnly, message, separate)).isTrue();
    }

    @Test
    void invalidLongAndCostlyRegexAreNonMatchingAndLoggedWithoutContent() {
        Logger logger = (Logger) LoggerFactory.getLogger(MailMatcher.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            MailMessageRecord message = message(
                    1L, 10L, D2, "secret-sender@example.com", "Secret Subject Content", false);

            MailFilter invalid = filter(99L, new MailFilterCriteria(
                    null, new TextCriterion(MatchMode.REGEX, "[unclosed"), null, null, null));
            assertThat(matcher.matches(invalid, message, List.of())).isFalse();

            MailFilter tooLong = filter(99L, new MailFilterCriteria(
                    null, new TextCriterion(MatchMode.REGEX, "a".repeat(201)),
                    null, null, null));
            assertThat(matcher.matches(tooLong, message, List.of())).isFalse();

            MailMatcher shortTimeoutMatcher = new MailMatcher(
                    repository, new MailFilterSettings(5, 200, Duration.ofMillis(1)));
            MailMessageRecord expensiveMessage = message(
                    2L, 10L, D2, "secret-sender@example.com",
                    "a".repeat(5000) + "!", false);
            MailFilter expensive = filter(99L, new MailFilterCriteria(
                    null, new TextCriterion(MatchMode.REGEX, "(a+)+$"), null, null, null));
            assertThat(shortTimeoutMatcher.matches(expensive, expensiveMessage, List.of()))
                    .isFalse();

            assertThat(appender.list).isNotEmpty();
            assertThat(appender.list).allSatisfy(event -> {
                assertThat(event.getFormattedMessage())
                        .contains("99")
                        .contains("subject")
                        .doesNotContain("Secret")
                        .doesNotContain("secret-sender")
                        .doesNotContain("aaaa");
            });
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void findMatchesPaginatesCandidatesInBatchesAndRequestsExactPrefilters() {
        for (long id = 1; id <= 105; id++) {
            String sender = id % 2 == 0 ? "match@example.com" : "other@example.com";
            repository.messages.add(message(id, 10L, D1.plusSeconds(id), sender, "Subject", false));
        }
        MailFilter filter = filter(10L, new MailFilterCriteria(
                new TextCriterion(MatchMode.CONTAINS, "match@"),
                null, null, null, D1.plusSeconds(1)));

        MailMatchPage page = matcher.findMatches(filter, 0, 20);

        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.content()).hasSize(20);
        assertThat(page.totalElements()).isEqualTo(52);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(repository.candidateCalls).isEqualTo(2);
        assertThat(repository.lastAccountId).isEqualTo(10L);
        assertThat(repository.lastReceivedFrom).isEqualTo(D1.plusSeconds(1));
        assertThat(repository.lastHasAttachments).isNull();
        assertThat(repository.attachmentBatchCalls).isZero();

        MailMatchPage lastPage = matcher.findMatches(filter, 2, 20);
        assertThat(lastPage.content()).hasSize(12);
        assertThat(lastPage.totalElements()).isEqualTo(52);
        MailMatchPage beyond = matcher.findMatches(filter, 10, 20);
        assertThat(beyond.content()).isEmpty();
        assertThat(beyond.totalElements()).isEqualTo(52);
        assertThat(beyond.totalPages()).isEqualTo(3);
    }

    @Test
    void findMatchesLoadsAttachmentsPerBatchOnlyWhenAttachmentCriteriaExist() {
        repository.messages.add(message(1L, 10L, D2, "sender@example.com", "Match", true));
        repository.messages.add(message(2L, 10L, D1, "sender@example.com", "Older", true));
        repository.messages.add(message(3L, 10L, D3, "sender@example.com", "No attachment", true));
        repository.attachmentsByMessage.put(1L, List.of(
                attachment(1L, 1L, "factura.pdf", "application/pdf")));
        repository.attachmentsByMessage.put(2L, List.of(
                attachment(2L, 2L, "otro.pdf", "application/pdf")));

        MailFilter filter = filter(10L, new MailFilterCriteria(
                null, null, true,
                new AttachmentCriteria(
                        new TextCriterion(MatchMode.CONTAINS, "factura"),
                        new TextCriterion(MatchMode.EQUALS, "application/pdf")),
                D2));

        MailMatchPage page = matcher.findMatches(filter, 0, 20);

        assertThat(page.content()).extracting(MailMessageRecord::gmailMessageId)
                .containsExactly("g1");
        assertThat(page.totalElements()).isEqualTo(1);
        assertThat(page.totalPages()).isEqualTo(1);
        assertThat(repository.attachmentBatchCalls).isEqualTo(1);
        assertThat(repository.lastReceivedFrom).isEqualTo(D2);
        assertThat(repository.lastHasAttachments).isTrue();
    }

    @Test
    void findMatchesHandlesNoCandidatesAndValidatesArguments() {
        MailFilter filter = filter(10L, new MailFilterCriteria(
                null, null, false, null, null));

        MailMatchPage empty = matcher.findMatches(filter, 0, 20);
        assertThat(empty.content()).isEmpty();
        assertThat(empty.totalElements()).isZero();
        assertThat(empty.totalPages()).isZero();
        assertThat(repository.attachmentBatchCalls).isZero();

        assertThatThrownBy(() -> matcher.findMatches(null, 0, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> matcher.findMatches(filter, -1, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> matcher.findMatches(filter, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> matcher.findMatches(filter, 0, 101))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> matcher.matches(null, message(
                1L, 10L, D2, "sender", "subject", false), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> matcher.matches(filter, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailMatcher(null, SETTINGS))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MailMatcher(repository, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static MailFilter filter(Long id, MailFilterCriteria criteria) {
        return new MailFilter(
                id, 10L, "Filter", null, criteria, "EXAMPLE_A", 5, false, false, NOW, 0);
    }

    private static MailFilter filter(
            Long id, Long accountId, MailFilterCriteria criteria) {
        return new MailFilter(
                id, accountId, "Filter", null, criteria, "EXAMPLE_A", 5, false, false, NOW, 0);
    }

    private static MailMessageRecord message(
            Long id,
            Long accountId,
            Instant receivedAt,
            String sender,
            String subject,
            boolean hasAttachments) {
        return new MailMessageRecord(
                id, accountId, "g" + id, "t" + id, sender, List.of("to@example.com"),
                subject, receivedAt, NOW, hasAttachments, "snippet");
    }

    private static MailAttachmentRecord attachment(
            Long id, Long messageId, String filename, String mimeType) {
        return new MailAttachmentRecord(
                id, messageId, "p" + id, null, filename, mimeType, 10L,
                null, null, MailAttachmentStatus.NOT_DOWNLOADED, null, null);
    }

    private static final class FakeMailMessageRepository implements MailMessageRepository {

        private final List<MailMessageRecord> messages = new ArrayList<>();
        private final Map<Long, List<MailAttachmentRecord>> attachmentsByMessage =
                new HashMap<>();
        private int candidateCalls;
        private int attachmentBatchCalls;
        private Long lastAccountId;
        private Instant lastReceivedFrom;
        private Boolean lastHasAttachments;

        @Override
        public boolean existsByAccountIdAndGmailMessageId(Long accountId, String gmailMessageId) {
            return false;
        }

        @Override
        public boolean existsByAccountId(Long accountId) {
            return false;
        }

        @Override
        public MailMessageRecord saveMessageWithAttachments(
                MailMessageRecord message, List<MailAttachmentRecord> attachments) {
            throw new UnsupportedOperationException();
        }

        @Override
        public MailMessagePage findPage(
                Long accountId, MailMessageFilter filter, int page, int size) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<MailMessageRecord> findById(Long messageId) {
            return Optional.empty();
        }

        @Override
        public List<MailAttachmentRecord> findAttachmentsByMessageId(Long messageId) {
            return List.of();
        }

        @Override
        public List<MailMessageRecord> findMatchCandidates(
                Long accountId, Instant receivedFrom, Boolean hasAttachments,
                int page, int size) {
            candidateCalls++;
            lastAccountId = accountId;
            lastReceivedFrom = receivedFrom;
            lastHasAttachments = hasAttachments;
            List<MailMessageRecord> filtered = messages.stream()
                    .filter(message -> Objects.equals(message.accountId(), accountId))
                    .filter(message -> receivedFrom == null
                            || !message.receivedAt().isBefore(receivedFrom))
                    .filter(message -> hasAttachments == null
                            || message.hasAttachments() == hasAttachments)
                    .sorted(Comparator.comparing(MailMessageRecord::receivedAt).reversed()
                            .thenComparing(Comparator.comparing(
                                    MailMessageRecord::id).reversed()))
                    .toList();
            int from = (int) Math.min((long) page * size, filtered.size());
            int to = (int) Math.min((long) from + size, filtered.size());
            return filtered.subList(from, to);
        }

        @Override
        public List<MailAttachmentRecord> findAttachmentsByMessageIds(List<Long> messageIds) {
            attachmentBatchCalls++;
            List<MailAttachmentRecord> result = new ArrayList<>();
            for (Long messageId : messageIds) {
                result.addAll(attachmentsByMessage.getOrDefault(messageId, List.of()));
            }
            return result;
        }

        @Override
        public List<MailMessageRecord> findReconciliationCandidates(
                Long accountId, Long afterId, int limit) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean reconcileMessageAttachments(
                Long messageId, boolean hasAttachments, List<MailAttachmentRecord> attachments) {
            throw new UnsupportedOperationException();
        }
    }
}
