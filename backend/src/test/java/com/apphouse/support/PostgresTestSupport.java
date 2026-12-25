package com.apphouse.support;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Soporte común de pruebas de integración con un PostgreSQL efímero compartido por la suite.
 *
 * <p>La imagen se fija por etiqueta exacta + digest (nunca {@code latest}) y puede sobrescribirse
 * mediante la propiedad o variable de entorno {@code APP_TEST_POSTGRES_IMAGE}.</p>
 */
public abstract class PostgresTestSupport {

    public static final String DEFAULT_POSTGRES_IMAGE =
            "postgres:17.6-alpine@sha256:ef257d85f76e48da1c64832459b59fcaba1a4dac97bf5d7450c77753542eee94";

    private static final PostgreSQLContainer POSTGRES = createAndStartContainer();

    protected static PostgreSQLContainer postgres() {
        return POSTGRES;
    }

    private static PostgreSQLContainer createAndStartContainer() {
        String image = System.getProperty(
                "APP_TEST_POSTGRES_IMAGE",
                System.getenv().getOrDefault("APP_TEST_POSTGRES_IMAGE", DEFAULT_POSTGRES_IMAGE));
        PostgreSQLContainer container = new PostgreSQLContainer(
                DockerImageName.parse(image).asCompatibleSubstituteFor("postgres"));
        container.start();
        return container;
    }

    @DynamicPropertySource
    public static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }
}
