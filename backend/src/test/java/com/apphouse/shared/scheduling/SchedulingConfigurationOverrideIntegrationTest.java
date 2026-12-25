package com.apphouse.shared.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import com.apphouse.audit.infrastructure.scheduler.LogRetentionScheduler;
import com.apphouse.support.PostgresTestSupport;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

@SpringBootTest(properties = {
        "app.initial-admin-email=scheduling-override-admin@test.local",
        "app.auth.frontend-url=http://localhost:4200",
        "app.scheduling.log-retention.lock-at-most-for=25m",
        "app.scheduling.log-retention.lock-at-least-for=30s"
})
class SchedulingConfigurationOverrideIntegrationTest extends PostgresTestSupport {

    @Autowired
    private Environment environment;

    @Test
    void propertyOverridesChangeResolvedLockDurations() throws Exception {
        SchedulerLock lock = LogRetentionScheduler.class
                .getMethod("purgeExpiredLogs")
                .getAnnotation(SchedulerLock.class);

        assertThat(lock).isNotNull();
        assertThat(environment.resolvePlaceholders(lock.lockAtMostFor())).isEqualTo("25m");
        assertThat(environment.resolvePlaceholders(lock.lockAtLeastFor())).isEqualTo("30s");
        assertThat(environment.getProperty("app.scheduling.log-retention.lock-at-most-for"))
                .isEqualTo("25m");
        assertThat(environment.getProperty("app.scheduling.log-retention.lock-at-least-for"))
                .isEqualTo("30s");
    }
}
