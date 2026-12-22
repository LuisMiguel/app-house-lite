package com.apphouse.shared.api.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Pruebas del manejo global de errores con MockMvc standalone y un controller *fixture*
 * que vive solo en el código de pruebas.
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new FixtureController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void methodArgumentNotValidReturns400WithFieldDetail() throws Exception {
        mockMvc.perform(post("/fixture/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("name"))
                .andExpect(jsonPath("$.path").value("/fixture/validate"));
    }

    @Test
    void constraintViolationReturns400ValidationError() throws Exception {
        mockMvc.perform(get("/fixture/constraint-violation"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void malformedRequestBodyReturns400MalformedRequest() throws Exception {
        mockMvc.perform(post("/fixture/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ esto no es json valido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.message").value("Peticion mal formada"));
    }

    @Test
    void noResourceFoundReturns404WithoutLeakingResource() throws Exception {
        mockMvc.perform(get("/fixture/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Recurso no encontrado"))
                .andExpect(content().string(not(containsString("secret-resource"))));
    }

    @Test
    void methodNotSupportedReturns405WithoutLeakingMethod() throws Exception {
        mockMvc.perform(get("/fixture/method-not-supported"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message").value("Metodo no permitido"))
                .andExpect(content().string(not(containsString("PATCH"))));
    }

    @Test
    void mediaTypeNotSupportedReturns415() throws Exception {
        mockMvc.perform(get("/fixture/media-type"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"))
                .andExpect(jsonPath("$.message").value("Tipo de contenido no soportado"))
                .andExpect(content().string(not(containsString("text/plain"))));
    }

    @Test
    void authenticationExceptionReturns401UniformWithoutLeakingMessage() throws Exception {
        mockMvc.perform(get("/fixture/unauthenticated"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.path").value("/fixture/unauthenticated"))
                .andExpect(content().string(not(containsString("sensitive-email"))));
    }

    @Test
    void accessDeniedExceptionReturns403UniformWithoutLeakingMessage() throws Exception {
        mockMvc.perform(get("/fixture/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.message").value("Acceso denegado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.path").value("/fixture/forbidden"))
                .andExpect(content().string(not(containsString("USER_PENDING"))));
    }

    @Test
    void genericExceptionReturns500WithoutLeakingMessage() throws Exception {
        mockMvc.perform(get("/fixture/error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Error interno"))
                .andExpect(jsonPath("$.path").value("/fixture/error"))
                .andExpect(content().string(not(containsString("sensitive-detail"))));
    }

    @RestController
    static class FixtureController {

        @PostMapping(value = "/fixture/validate", consumes = MediaType.APPLICATION_JSON_VALUE)
        public void validate(@Valid @RequestBody FixtureRequest request) {
            // No-op: el objetivo es disparar la validación.
        }

        @GetMapping("/fixture/constraint-violation")
        public void constraintViolation() {
            throw new ConstraintViolationException("invalid", Set.of());
        }

        @GetMapping("/fixture/not-found")
        public void notFound() throws Exception {
            throw new NoResourceFoundException(HttpMethod.GET, "secret-resource", "not found");
        }

        @GetMapping("/fixture/method-not-supported")
        public void methodNotSupported() throws Exception {
            throw new HttpRequestMethodNotSupportedException("PATCH");
        }

        @GetMapping("/fixture/media-type")
        public void mediaTypeNotSupported() throws Exception {
            throw new HttpMediaTypeNotSupportedException(
                    MediaType.TEXT_PLAIN, java.util.List.of(MediaType.APPLICATION_JSON));
        }

        @GetMapping("/fixture/unauthenticated")
        public void unauthenticated() {
            throw new InsufficientAuthenticationException("sensitive-email@example.com");
        }

        @GetMapping("/fixture/forbidden")
        public void forbidden() {
            throw new AccessDeniedException("USER_PENDING");
        }

        @GetMapping("/fixture/error")
        public void error() {
            throw new IllegalStateException("sensitive-detail");
        }
    }

    record FixtureRequest(@NotBlank String name) {
    }
}
