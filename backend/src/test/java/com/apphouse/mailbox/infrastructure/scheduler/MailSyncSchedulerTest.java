package com.apphouse.mailbox.infrastructure.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.apphouse.mailbox.domain.port.in.MailSyncUseCase;
import java.lang.reflect.Method;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;

class MailSyncSchedulerTest {

    @Test
    void declaresScheduledMethodWithConfigurableCronAndUtcZone() throws Exception {
        Method method = MailSyncScheduler.class.getMethod("syncConnectedAccounts");
        Scheduled scheduled = method.getAnnotation(Scheduled.class);

        assertThat(scheduled).isNotNull();
        assertThat(scheduled.cron()).isEqualTo("${app.mailbox.sync.cron:0 0 4 * * *}");
        assertThat(scheduled.zone()).isEqualTo("UTC");
    }

    @Test
    void resolvesConfiguredAndDefaultCronExpressions() {
        assertThat(scheduledCron(Map.of("app.mailbox.sync.cron", "0 15 6 * * *")))
                .isEqualTo("0 15 6 * * *");
        assertThat(scheduledCron(Map.of())).isEqualTo("0 0 4 * * *");
    }

    @Test
    void successDelegatesToUseCaseAndLogsProcessedCount() {
        MailSyncUseCase useCase = mock(MailSyncUseCase.class);
        given(useCase.syncConnectedAccounts()).willReturn(2);
        MailSyncScheduler scheduler = new MailSyncScheduler(useCase);
        Logger logger = (Logger) LoggerFactory.getLogger(MailSyncScheduler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            scheduler.syncConnectedAccounts();
        } finally {
            logger.detachAppender(appender);
        }

        verify(useCase).syncConnectedAccounts();
        assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                .anyMatch(message -> message.contains("accountsProcessed=2"));
    }

    @Test
    void runtimeFailureIsLoggedAndDoesNotPropagate() {
        MailSyncUseCase useCase = mock(MailSyncUseCase.class);
        given(useCase.syncConnectedAccounts())
                .willThrow(new IllegalStateException("database unavailable"));
        MailSyncScheduler scheduler = new MailSyncScheduler(useCase);
        Logger logger = (Logger) LoggerFactory.getLogger(MailSyncScheduler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            scheduler.syncConnectedAccounts();
        } finally {
            logger.detachAppender(appender);
        }

        verify(useCase).syncConnectedAccounts();
        assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                .anyMatch(message -> message.contains("Mailbox scheduled sync failed")
                        && message.contains("database unavailable"));
    }

    private static String scheduledCron(Map<String, Object> properties) {
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources()
                    .addFirst(new MapPropertySource("test", properties));
            MailSyncUseCase useCase = mock(MailSyncUseCase.class);
            context.registerBean(MailSyncUseCase.class, () -> useCase);
            context.registerBean(
                    MailSyncScheduler.class, () -> new MailSyncScheduler(useCase));
            context.registerBean(ScheduledAnnotationBeanPostProcessor.class);
            context.refresh();
            ScheduledTaskHolder holder = context.getBean(ScheduledTaskHolder.class);
            assertThat(holder.getScheduledTasks()).hasSize(1);
            ScheduledTask scheduledTask = holder.getScheduledTasks().iterator().next();
            assertThat(scheduledTask.getTask()).isInstanceOf(CronTask.class);
            return ((CronTask) scheduledTask.getTask()).getExpression();
        }
    }
}
