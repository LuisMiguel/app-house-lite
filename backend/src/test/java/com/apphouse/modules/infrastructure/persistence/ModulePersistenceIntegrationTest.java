package com.apphouse.modules.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.modules.domain.model.Module;
import com.apphouse.modules.domain.port.out.ModuleRepository;
import com.apphouse.support.PostgresTestSupport;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "app.initial-admin-email=admin@test.local",
        "app.auth.frontend-url=http://localhost:4200"
})
class ModulePersistenceIntegrationTest extends PostgresTestSupport {

    @Autowired
    private ModuleRepository moduleRepository;

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void cleanUp() {
        new JdbcTemplate(dataSource)
                .update("DELETE FROM app_module WHERE code = ?", "version-test-module");
    }

    @Test
    void seedModulesHaveVersionZero() {
        for (String code : java.util.List.of("users", "groups", "modules", "access-logs")) {
            assertThat(moduleRepository.findByCode(code))
                    .isPresent()
                    .get()
                    .satisfies(module -> assertThat(module.version()).isZero());
        }
    }

    @Test
    void optimisticLockConflictDetectedOnStaleModuleVersion() {
        Module saved = moduleRepository.save(
                new Module(null, "version-test-module", "Version test", "desc", true));
        assertThat(saved.id()).isNotNull();
        assertThat(saved.version()).isZero();

        Module updated = moduleRepository.save(new Module(
                saved.id(), saved.code(), "Updated name", saved.description(), saved.active(),
                saved.version()));
        assertThat(updated.version()).isEqualTo(1);

        Module stale = new Module(
                saved.id(), saved.code(), "Stale name", saved.description(), saved.active(),
                saved.version());
        assertThatThrownBy(() -> moduleRepository.save(stale))
                .isInstanceOf(OptimisticLockingFailureException.class);

        Module reloaded = moduleRepository.findByCode("version-test-module").orElseThrow();
        assertThat(reloaded.name()).isEqualTo("Updated name");
        assertThat(reloaded.version()).isEqualTo(1);
    }
}
