package com.apphouse.shared.api.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.web.csrf.CsrfException;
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

    private static final String VALID_BODY =
            "{\"name\":\"ok\",\"code\":\"abc\",\"tag\":\"ABC\",\"quantity\":1,\"version\":0}";

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new FixtureController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void methodArgumentNotValidReturns400WithFieldDetailAndFieldErrors() throws Exception {
        mockMvc.perform(post("/fixture/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"code\":\"abc\",\"tag\":\"ABC\","
                                + "\"quantity\":1,\"version\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Error de validación"))
                .andExpect(jsonPath("$.details[0].field").value("name"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("REQUIRED"))
                .andExpect(jsonPath("$.fieldErrors[0].message").exists())
                .andExpect(jsonPath("$.path").value("/fixture/validate"));
    }

    @Test
    void sizeConstraintMapsToSizeCode() throws Exception {
        mockMvc.perform(post("/fixture/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"ok\",\"code\":\"123456\",\"tag\":\"ABC\","
                                + "\"quantity\":1,\"version\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("code"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("SIZE"));
    }

    @Test
    void patternConstraintMapsToPatternCode() throws Exception {
        mockMvc.perform(post("/fixture/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"ok\",\"code\":\"abc\",\"tag\":\"abc\","
                                + "\"quantity\":1,\"version\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("tag"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("PATTERN"));
    }

    @Test
    void minConstraintMapsToSizeCode() throws Exception {
        mockMvc.perform(post("/fixture/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"ok\",\"code\":\"abc\",\"tag\":\"ABC\","
                                + "\"quantity\":0,\"version\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("quantity"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("SIZE"));
    }

    @Test
    void missingVersionMapsToRequiredFieldError() throws Exception {
        mockMvc.perform(post("/fixture/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"ok\",\"code\":\"abc\",\"tag\":\"ABC\","
                                + "\"quantity\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("version"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("REQUIRED"));
    }

    @Test
    void typeMismatchMapsToInvalidValueCode() throws Exception {
        mockMvc.perform(post("/fixture/form")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("name", "ok")
                        .param("code", "abc")
                        .param("tag", "ABC")
                        .param("quantity", "not-a-number")
                        .param("version", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("quantity"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("INVALID_VALUE"));
    }

    @Test
    void constraintViolationReturns400ValidationErrorWithFieldError() throws Exception {
        mockMvc.perform(get("/fixture/constraint-violation"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Error de validación"))
                .andExpect(jsonPath("$.details[0].field").value("email"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("email"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("REQUIRED"));
    }

    @Test
    void malformedRequestBodyReturns400MalformedRequestWithEmptyFieldErrors() throws Exception {
        mockMvc.perform(post("/fixture/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ esto no es json valido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.message").value("Peticion mal formada"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void noResourceFoundReturns404WithoutLeakingResource() throws Exception {
        mockMvc.perform(get("/fixture/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Recurso no encontrado"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(content().string(not(containsString("secret-resource"))));
    }

    @Test
    void methodNotSupportedReturns405WithoutLeakingMethod() throws Exception {
        mockMvc.perform(get("/fixture/method-not-supported"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message").value("Metodo no permitido"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(content().string(not(containsString("PATCH"))));
    }

    @Test
    void mediaTypeNotSupportedReturns415() throws Exception {
        mockMvc.perform(get("/fixture/media-type"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"))
                .andExpect(jsonPath("$.message").value("Tipo de contenido no soportado"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(content().string(not(containsString("text/plain"))));
    }

    @Test
    void authenticationExceptionReturns401UniformWithoutLeakingMessage() throws Exception {
        mockMvc.perform(get("/fixture/unauthenticated"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("No autenticado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/fixture/unauthenticated"))
                .andExpect(content().string(not(containsString("sensitive-email"))));
    }

    @Test
    void accessDeniedExceptionReturns403UniformWithoutLeakingMessage() throws Exception {
        mockMvc.perform(get("/fixture/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Acceso denegado"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/fixture/forbidden"))
                .andExpect(content().string(not(containsString("USER_PENDING"))));
    }

    @Test
    void csrfExceptionReturns403CsrfTokenInvalidWithoutLeakingMessage() throws Exception {
        mockMvc.perform(get("/fixture/csrf-invalid"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("CSRF_TOKEN_INVALID"))
                .andExpect(jsonPath("$.message").value("Token CSRF inválido"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/fixture/csrf-invalid"))
                .andExpect(content().string(not(containsString("sensitive-csrf-token"))));
    }

    @Test
    void springOptimisticLockFailureReturns409ConflictWithoutDetails() throws Exception {
        mockMvc.perform(get("/fixture/optimistic-lock-spring"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"))
                .andExpect(jsonPath("$.message").value(
                        "El recurso fue modificado por otra operación; recarga y vuelve a intentarlo"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/fixture/optimistic-lock-spring"))
                .andExpect(content().string(not(containsString("sensitive-version-detail"))));
    }

    @Test
    void apiExceptionReturnsItsErrorCodeWithoutDetails() throws Exception {
        mockMvc.perform(get("/fixture/api-exception-system-protected"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("SYSTEM_MODULE_PROTECTED"))
                .andExpect(jsonPath("$.message").value(
                        "Los módulos del sistema no se pueden desactivar"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/fixture/api-exception-system-protected"));
    }

    @Test
    void apiExceptionWithFieldErrorsReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(get("/fixture/api-exception-field-errors"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("processorPassword"))
                .andExpect(jsonPath("$.details[0].message").value("Cannot be combined"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("processorPassword"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("INVALID_VALUE"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("Cannot be combined"))
                .andExpect(jsonPath("$.fieldErrors[1].field").value("clearProcessorPassword"))
                .andExpect(jsonPath("$.fieldErrors[1].code").value("INVALID_VALUE"));
    }

    @Test
    void jakartaOptimisticLockExceptionReturns409Conflict() throws Exception {
        mockMvc.perform(get("/fixture/optimistic-lock-jakarta"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("OPTIMISTIC_LOCK_CONFLICT"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(content().string(not(containsString("sensitive-version-detail"))));
    }

    @Test
    void genericExceptionReturns500WithoutLeakingMessage() throws Exception {
        mockMvc.perform(get("/fixture/error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Error interno"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(jsonPath("$.path").value("/fixture/error"))
                .andExpect(content().string(not(containsString("sensitive-detail"))));
    }

    @Test
    void validRequestSucceeds() throws Exception {
        mockMvc.perform(post("/fixture/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isOk());
    }

    @RestController
    static class FixtureController {

        @PostMapping(value = "/fixture/validate", consumes = MediaType.APPLICATION_JSON_VALUE)
        public void validate(@Valid @RequestBody FixtureRequest request) {
            // No-op: el objetivo es disparar la validación.
        }

        @PostMapping("/fixture/form")
        public void validateForm(@Valid @org.springframework.web.bind.annotation.ModelAttribute
                FormRequest request) {
            // No-op: el objetivo es disparar el binding con typeMismatch.
        }

        @GetMapping("/fixture/constraint-violation")
        public void constraintViolation() {
            Set<ConstraintViolation<ViolationBean>> violations =
                    Validation.buildDefaultValidatorFactory().getValidator()
                            .validate(new ViolationBean(""));
            throw new ConstraintViolationException(violations);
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

        @GetMapping("/fixture/csrf-invalid")
        public void csrfInvalid() {
            throw new CsrfException("sensitive-csrf-token");
        }

        @GetMapping("/fixture/optimistic-lock-spring")
        public void optimisticLockSpring() {
            throw new ObjectOptimisticLockingFailureException("Entity", "sensitive-version-detail");
        }

        @GetMapping("/fixture/optimistic-lock-jakarta")
        public void optimisticLockJakarta() {
            throw new OptimisticLockException("sensitive-version-detail");
        }

        @GetMapping("/fixture/api-exception-system-protected")
        public void apiExceptionSystemProtected() {
            throw new ApiException(ErrorCode.SYSTEM_MODULE_PROTECTED);
        }

        @GetMapping("/fixture/api-exception-field-errors")
        public void apiExceptionFieldErrors() {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    List.of(
                            new FieldErrorDetail(
                                    "processorPassword",
                                    FieldErrorCode.INVALID_VALUE.name(),
                                    "Cannot be combined"),
                            new FieldErrorDetail(
                                    "clearProcessorPassword",
                                    FieldErrorCode.INVALID_VALUE.name(),
                                    "Cannot be combined")));
        }

        @GetMapping("/fixture/error")
        public void error() {
            throw new IllegalStateException("sensitive-detail");
        }
    }

    record FixtureRequest(
            @NotBlank String name,
            @Size(max = 5) String code,
            @Pattern(regexp = "[A-Z]+") String tag,
            @Min(1) Integer quantity,
            @NotNull Integer version) {
    }

    static class ViolationBean {

        @NotBlank
        private final String email;

        ViolationBean(String email) {
            this.email = email;
        }
    }

    static class FormRequest {

        @NotBlank
        private String name;

        private String code;

        private String tag;

        @Min(1)
        private Integer quantity;

        private Integer version;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }

        public String getTag() {
            return tag;
        }

        public void setTag(String tag) {
            this.tag = tag;
        }

        public Integer getQuantity() {
            return quantity;
        }

        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }

        public Integer getVersion() {
            return version;
        }

        public void setVersion(Integer version) {
            this.version = version;
        }
    }
}
