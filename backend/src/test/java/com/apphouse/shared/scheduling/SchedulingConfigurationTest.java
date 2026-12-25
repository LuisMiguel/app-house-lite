package com.apphouse.shared.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.audit.infrastructure.config.AuditConfiguration;
import com.apphouse.audit.infrastructure.scheduler.LogRetentionScheduler;
import java.lang.reflect.Method;
import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

class SchedulingConfigurationTest {

    @Test
    void enablesSchedulingAndSchedulerLockInSingleSharedConfiguration() {
        assertThat(SchedulingConfiguration.class.getAnnotation(EnableScheduling.class)).isNotNull();
        EnableSchedulerLock lock = SchedulingConfiguration.class
                .getAnnotation(EnableSchedulerLock.class);
        assertThat(lock).isNotNull();
        assertThat(lock.defaultLockAtMostFor()).isEqualTo("10m");
        assertThat(AuditConfiguration.class.getAnnotation(EnableScheduling.class)).isNull();
    }

    @Test
    void createsJdbcTemplateLockProvider() {
        LockProvider provider = new SchedulingConfiguration()
                .lockProvider(Mockito.mock(DataSource.class));

        assertThat(provider).isInstanceOf(JdbcTemplateLockProvider.class);
    }

    @Test
    void logRetentionSchedulerDeclaresConfiguredLockProperties() throws Exception {
        Method method = LogRetentionScheduler.class.getMethod("purgeExpiredLogs");
        SchedulerLock lock = method.getAnnotation(SchedulerLock.class);

        assertThat(lock).isNotNull();
        assertThat(lock.name()).isEqualTo("log-retention");
        assertThat(lock.lockAtMostFor())
                .isEqualTo("${app.scheduling.log-retention.lock-at-most-for}");
        assertThat(lock.lockAtLeastFor())
                .isEqualTo("${app.scheduling.log-retention.lock-at-least-for}");
        assertThat(method.getAnnotation(Scheduled.class)).isNotNull();
    }
}
