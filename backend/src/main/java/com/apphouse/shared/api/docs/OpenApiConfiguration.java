package com.apphouse.shared.api.docs;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadatos del contrato OpenAPI (título y versión) exigidos por DESIGN-001 (VAL-004).
 */
@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI appHouseOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("app-house API")
                        .version("v1"));
    }
}
