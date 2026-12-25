package com.apphouse.shared.scheduling;

import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Configuración compartida de tareas programadas con bloqueo distribuido sobre PostgreSQL.
 *
 * <p>Habilita la planificación de Spring y ShedLock en un único punto, y proporciona el
 * {@code LockProvider} JDBC que usa la tabla {@code shedlock} y la hora UTC de la base de datos
 * ({@code usingDbTime}). Cada tarea declara su nombre y duraciones configurables por propiedades
 * {@code app.scheduling.<tarea>.lock-at-most-for} y
 * {@code app.scheduling.<tarea>.lock-at-least-for}.</p>
 */
@Configuration
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "10m")
public class SchedulingConfiguration {

    @Bean
    public LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(
                JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(new JdbcTemplate(dataSource))
                        .usingDbTime()
                        .build());
    }
}
