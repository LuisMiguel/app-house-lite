package com.apphouse.shared.api.docs;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadatos del contrato OpenAPI (título y versión) y documentación de la autenticación:
 * esquema de cookie de sesión, endpoints OAuth2/OIDC de login y callback, y seguridad de
 * {@code /api/v1/auth/me} y {@code /api/v1/auth/logout}.
 */
@Configuration
public class OpenApiConfiguration {

    public static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = "application/json";
    private static final String AUTH_TAG = "auth";

    @Bean
    public OpenAPI appHouseOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("app-house API")
                        .version("v1"))
                .components(new Components()
                        .addSecuritySchemes(SESSION_COOKIE_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.COOKIE)
                                .name("JSESSIONID")
                                .description("Cookie de sesión HTTP emitida tras el login con Google "
                                        + "(HttpOnly, SameSite=Lax, Secure configurable).")));
    }

    @Bean
    public OpenApiCustomizer authenticationOpenApiCustomizer() {
        return openApi -> {
            if (openApi.getPaths() == null) {
                openApi.setPaths(new Paths());
            }
            addOAuth2LoginPaths(openApi);
            applySessionSecurity(openApi, "/api/v1/auth/me", PathItem::getGet);
            applySessionSecurity(openApi, "/api/v1/auth/logout", PathItem::getPost);
        };
    }

    private static void addOAuth2LoginPaths(OpenAPI openApi) {
        openApi.getPaths().addPathItem("/oauth2/authorization/google", new PathItem()
                .get(new Operation()
                        .summary("Iniciar login con Google")
                        .description("Inicia el flujo Authorization Code + OIDC contra Google. "
                                + "Responde 302 hacia accounts.google.com; 403 con ErrorResponse "
                                + "si la configuración no permite iniciar el flujo.")
                        .tags(List.of(AUTH_TAG))
                        .responses(new ApiResponses()
                                .addApiResponse("302", new ApiResponse()
                                        .description("Redirección a Google para autorizar")
                                        .addHeaderObject("Location", new Header()
                                                .description("URL de autorización de Google")
                                                .schema(new StringSchema())))
                                .addApiResponse("403", errorResponse("Acceso denegado")))));

        openApi.getPaths().addPathItem("/login/oauth2/code/google", new PathItem()
                .get(new Operation()
                        .summary("Callback OAuth2/OIDC de Google")
                        .description("Recibe el código de autorización de Google. Si el usuario "
                                + "está APPROVED redirige 302 a la URI configurada; si falla la "
                                + "autenticación responde 401 y si la cuenta es rechazada 403, "
                                + "ambos con ErrorResponse uniforme.")
                        .tags(List.of(AUTH_TAG))
                        .responses(new ApiResponses()
                                .addApiResponse("302", new ApiResponse()
                                        .description("Login completado; redirección a la URI de éxito")
                                        .addHeaderObject("Location", new Header()
                                                .description("URI de redirección tras el login")
                                                .schema(new StringSchema())))
                                .addApiResponse("401", errorResponse("No autenticado"))
                                .addApiResponse("403", errorResponse("Acceso denegado")))));
    }

    private static void applySessionSecurity(
            OpenAPI openApi, String path, java.util.function.Function<PathItem, Operation> operation) {
        PathItem item = openApi.getPaths().get(path);
        if (item == null) {
            return;
        }
        Operation op = operation.apply(item);
        if (op != null) {
            op.setSecurity(List.of(new SecurityRequirement().addList(SESSION_COOKIE_SCHEME)));
        }
    }

    private static ApiResponse errorResponse(String description) {
        return new ApiResponse()
                .description(description)
                .content(new Content().addMediaType(JSON, new MediaType()
                        .schema(new Schema<>().$ref("#/components/schemas/ErrorResponse"))));
    }
}
