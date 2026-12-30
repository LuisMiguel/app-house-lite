package com.apphouse.mailfilters.api;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.model.WriteOperationForbiddenException;
import com.apphouse.mailbox.domain.model.MailAccountNotFoundException;
import com.apphouse.mailfilters.api.dto.CreateMailFilterRequest;
import com.apphouse.mailfilters.api.dto.MailFilterAccountOptionResponse;
import com.apphouse.mailfilters.api.dto.MailFilterLimitsResponse;
import com.apphouse.mailfilters.api.dto.MailFilterMatchPageResponse;
import com.apphouse.mailfilters.api.dto.MailFilterPageResponse;
import com.apphouse.mailfilters.api.dto.MailFilterResponse;
import com.apphouse.mailfilters.api.dto.ProcessorResponse;
import com.apphouse.mailfilters.api.dto.UpdateMailFilterRequest;
import com.apphouse.mailfilters.api.mapper.MailFilterApiMapper;
import com.apphouse.mailfilters.domain.model.CreateMailFilterCommand;
import com.apphouse.mailfilters.domain.model.InvalidFilterCriteriaException;
import com.apphouse.mailfilters.domain.model.InvalidPeriodicityException;
import com.apphouse.mailfilters.domain.model.InvalidProcessorPasswordChangeException;
import com.apphouse.mailfilters.domain.model.InvalidRegexException;
import com.apphouse.mailfilters.domain.model.MailFilterAccountDisabledException;
import com.apphouse.mailfilters.domain.model.MailFilterCriteria;
import com.apphouse.mailfilters.domain.model.MailFilterNameDuplicatedException;
import com.apphouse.mailfilters.domain.model.MailFilterNotFoundException;
import com.apphouse.mailfilters.domain.model.MailFilterQuery;
import com.apphouse.mailfilters.domain.model.MailFilterView;
import com.apphouse.mailfilters.domain.model.MailFilterViewPage;
import com.apphouse.mailfilters.domain.model.MailMatchPage;
import com.apphouse.mailfilters.domain.model.ProcessorNotFoundException;
import com.apphouse.mailfilters.domain.model.ProcessorPasswordChange;
import com.apphouse.mailfilters.domain.model.UpdateMailFilterCommand;
import com.apphouse.mailfilters.domain.port.in.MailFilterUseCase;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import com.apphouse.shared.api.error.ErrorResponse;
import com.apphouse.shared.api.error.FieldErrorCode;
import com.apphouse.shared.api.error.FieldErrorDetail;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador de entrada REST de filtros de correo. Sin lógica de negocio: delega en el caso de uso y
 * traduce sus rechazos a excepciones uniformes.
 */
@RestController
@RequestMapping("/api/v1/mail-filters")
@Validated
public class MailFilterController {

    private static final String SESSION_COOKIE_SCHEME = "sessionCookie";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final MailFilterUseCase mailFilterUseCase;
    private final MailFilterApiMapper mapper;

    public MailFilterController(
            MailFilterUseCase mailFilterUseCase, MailFilterApiMapper mapper) {
        this.mailFilterUseCase = mailFilterUseCase;
        this.mapper = mapper;
    }

    @Operation(
            summary = "Crear un filtro de correo",
            description = "Crea un filtro siempre inactivo en la cuenta indicada dentro del "
                    + "subárbol visible del actor. Valida criterios, regex acotada, procesador del "
                    + "catálogo y periodicidad mínima; el nombre es único por cuenta entre filtros "
                    + "no eliminados. La contraseña de procesado es opcional, de solo escritura y "
                    + "se guarda cifrada; nunca se devuelve en la respuesta. Requiere rol ADMIN "
                    + "sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "201",
            description = "Filtro creado inactivo",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Validación fallida, regex inválida, procesador inexistente o periodicidad insuficiente",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Rol distinto de ADMIN en alcance o token CSRF inválido",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Nombre de filtro duplicado en la cuenta",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public MailFilterResponse create(
            @Valid @RequestBody CreateMailFilterRequest request, Authentication authentication) {
        try {
            MailFilterCriteria criteria = mapper.toCriteria(request.criteria());
            ProcessorPasswordChange passwordChange =
                    mapper.toCreatePasswordChange(request.processorPassword());
            MailFilterView created = mailFilterUseCase.createFilter(
                    authentication.getName(),
                    new CreateMailFilterCommand(
                            request.name(),
                            request.description(),
                            request.accountId(),
                            criteria,
                            request.processorCode(),
                            request.periodicityMinutes(),
                            passwordChange));
            return mapper.toResponse(created);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Listar filtros de correo visibles",
            description = "Devuelve los filtros no eliminados de cuentas en el subárbol visible "
                    + "del actor paginados por id ascendente (page >= 0, 1 <= size <= 100; por "
                    + "defecto page=0 y size=20), con filtros opcionales por cuenta y estado "
                    + "activo. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Página de filtros visibles",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterPageResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Paginación inválida",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Módulo inaccesible o actor sin alcance de grupos",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public MailFilterPageResponse list(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "accountId", required = false) Long accountId,
            @RequestParam(name = "active", required = false) Boolean active,
            Authentication authentication) {
        try {
            MailFilterViewPage result = mailFilterUseCase.listFilters(
                    authentication.getName(),
                    new MailFilterQuery(accountId, active, page, size));
            return mapper.toPageResponse(result);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Consultar un filtro de correo",
            description = "Devuelve el filtro no eliminado si su cuenta pertenece al subárbol "
                    + "visible del actor; si no existe o queda fuera responde 404. Requiere rol "
                    + "READER o ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Filtro encontrado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Filtro o cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailFilterResponse get(@PathVariable Long id, Authentication authentication) {
        try {
            return mapper.toResponse(
                    mailFilterUseCase.getFilter(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Modificar un filtro de correo",
            description = "Modifica nombre, descripción, cuenta, criterios, procesador y "
                    + "periodicidad con la versión leída previamente; no altera el estado activo "
                    + "ni el histórico de procesado. Valida alcance en la cuenta actual y, si "
                    + "cambia, en la nueva. La contraseña de procesado omitida o vacía conserva "
                    + "la actual, una cadena no vacía la sustituye y clearProcessorPassword=true "
                    + "la elimina; enviar ambas a la vez es 400 VALIDATION_ERROR. Requiere rol "
                    + "ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Filtro actualizado con nueva versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Validación fallida, regex inválida, procesador inexistente o periodicidad insuficiente",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Rol distinto de ADMIN en alcance o token CSRF inválido",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Filtro o cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "Nombre duplicado en la cuenta o conflicto de versión",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping(
            value = "/{id}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public MailFilterResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMailFilterRequest request,
            Authentication authentication) {
        try {
            MailFilterCriteria criteria = mapper.toCriteria(request.criteria());
            ProcessorPasswordChange passwordChange = mapper.toUpdatePasswordChange(
                    request.processorPassword(), request.clearProcessorPassword());
            MailFilterView updated = mailFilterUseCase.updateFilter(
                    authentication.getName(),
                    id,
                    new UpdateMailFilterCommand(
                            request.name(),
                            request.description(),
                            request.accountId(),
                            criteria,
                            request.processorCode(),
                            request.periodicityMinutes(),
                            passwordChange,
                            request.version()));
            return mapper.toResponse(updated);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Activar un filtro de correo",
            description = "Activa el filtro si su cuenta existe y no está DISABLED (si lo está "
                    + "responde 409 MAIL_FILTER_ACCOUNT_DISABLED). Si ya estaba activo devuelve "
                    + "el filtro sin cambios. Requiere rol ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Filtro activado o ya activo",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Rol distinto de ADMIN en alcance o token CSRF inválido",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Filtro o cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "La cuenta de correo del filtro está DISABLED",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(value = "/{id}/activate", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailFilterResponse activate(@PathVariable Long id, Authentication authentication) {
        try {
            return mapper.toResponse(
                    mailFilterUseCase.activateFilter(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Desactivar un filtro de correo",
            description = "Desactiva el filtro si estaba activo; si ya estaba inactivo devuelve "
                    + "el filtro sin cambios. No comprueba el estado de la cuenta. Requiere rol "
                    + "ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Filtro desactivado o ya inactivo",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Rol distinto de ADMIN en alcance o token CSRF inválido",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Filtro o cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping(value = "/{id}/deactivate", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailFilterResponse deactivate(@PathVariable Long id, Authentication authentication) {
        try {
            return mapper.toResponse(
                    mailFilterUseCase.deactivateFilter(authentication.getName(), id));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Eliminar un filtro de correo",
            description = "Si el filtro no tiene histórico de procesado lo borra físicamente; si "
                    + "lo tiene lo marca como eliminado y desactivado conservando el histórico y "
                    + "liberando el nombre. Ambos casos responden 204 y auditan "
                    + "MAIL_FILTER_DELETED. Requiere rol ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(responseCode = "204", description = "Filtro eliminado")
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Rol distinto de ADMIN en alcance o token CSRF inválido",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Filtro o cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication authentication) {
        try {
            mailFilterUseCase.deleteFilter(authentication.getName(), id);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Vista previa de correos que coinciden con un filtro",
            description = "Devuelve los correos ya registrados de la cuenta que coinciden con los "
                    + "criterios actuales del filtro, también si el filtro está inactivo, "
                    + "paginados de forma exacta (page >= 0, 1 <= size <= 100; por defecto "
                    + "page=0 y size=20). Requiere rol READER o ADMIN sobre el módulo "
                    + "'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Página exacta de correos coincidentes",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterMatchPageResponse.class)))
    @ApiResponse(
            responseCode = "400",
            description = "Paginación inválida",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Filtro o cuenta inexistente, fuera del subárbol visible o módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/{id}/matches", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailFilterMatchPageResponse matches(
            @PathVariable Long id,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        try {
            MailMatchPage result =
                    mailFilterUseCase.findMatches(authentication.getName(), id, page, size);
            return mapper.toMatchPageResponse(result);
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Listar cuentas visibles para filtros de correo",
            description = "Devuelve la proyección de solo lectura de las cuentas cuyo grupo "
                    + "pertenece al subárbol visible del actor, ordenadas por id ascendente: "
                    + "id, name, groupId y groupName si el grupo se resuelve. Nunca expone email, "
                    + "token ni estado. Requiere rol READER o ADMIN sobre el módulo "
                    + "'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Cuentas visibles ordenadas por id",
            content = @Content(
                    mediaType = JSON,
                    array = @ArraySchema(
                            schema = @Schema(implementation = MailFilterAccountOptionResponse.class))))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Módulo inaccesible o actor sin alcance de grupos",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/accounts", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<MailFilterAccountOptionResponse> accounts(Authentication authentication) {
        try {
            return mapper.toAccountOptionResponses(
                    mailFilterUseCase.listAccountOptions(authentication.getName()));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Consultar límites de configuración de filtros",
            description = "Devuelve la periodicidad mínima en minutos y la longitud máxima de "
                    + "regex efectivas del módulo para validar en cliente. No expone timeout ni "
                    + "secretos. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Límites efectivos del módulo",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = MailFilterLimitsResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Módulo inaccesible o actor sin alcance de grupos",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/settings", produces = MediaType.APPLICATION_JSON_VALUE)
    public MailFilterLimitsResponse settings(Authentication authentication) {
        try {
            return mapper.toLimitsResponse(
                    mailFilterUseCase.getLimits(authentication.getName()));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    @Operation(
            summary = "Listar procesadores de correo disponibles",
            description = "Devuelve los códigos estables del catálogo de procesadores ordenados "
                    + "alfabéticamente. Es un catálogo global: no exige alcance de grupo. Requiere "
                    + "rol READER o ADMIN sobre el módulo 'mail-filters'.",
            tags = "mail-filters",
            security = @SecurityRequirement(name = SESSION_COOKIE_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Catálogo de procesadores ordenado",
            content = @Content(
                    mediaType = JSON,
                    array = @ArraySchema(
                            schema = @Schema(implementation = ProcessorResponse.class))))
    @ApiResponse(
            responseCode = "401",
            description = "No autenticado o usuario no aprobado",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Módulo inaccesible",
            content = @Content(
                    mediaType = JSON,
                    schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping(value = "/processors", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<ProcessorResponse> processors(Authentication authentication) {
        try {
            return mapper.toProcessorResponses(
                    mailFilterUseCase.listProcessors(authentication.getName()));
        } catch (RuntimeException ex) {
            throw translate(ex);
        }
    }

    private static RuntimeException translate(RuntimeException ex) {
        if (ex instanceof AuthenticationRequiredException) {
            return new InsufficientAuthenticationException("Authentication required");
        }
        if (ex instanceof ModuleInaccessibleException
                || ex instanceof ScopeViolationException
                || ex instanceof MailFilterNotFoundException
                || ex instanceof MailAccountNotFoundException) {
            return new ApiException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (ex instanceof WriteOperationForbiddenException) {
            return new AccessDeniedException("Access denied");
        }
        if (ex instanceof InvalidRegexException) {
            return new ApiException(ErrorCode.INVALID_REGEX);
        }
        if (ex instanceof MailFilterNameDuplicatedException) {
            return new ApiException(ErrorCode.MAIL_FILTER_NAME_DUPLICATED);
        }
        if (ex instanceof ProcessorNotFoundException) {
            return new ApiException(ErrorCode.PROCESSOR_NOT_FOUND);
        }
        if (ex instanceof InvalidPeriodicityException) {
            return new ApiException(ErrorCode.INVALID_PERIODICITY);
        }
        if (ex instanceof MailFilterAccountDisabledException) {
            return new ApiException(ErrorCode.MAIL_FILTER_ACCOUNT_DISABLED);
        }
        if (ex instanceof InvalidFilterCriteriaException) {
            return new ApiException(ErrorCode.VALIDATION_ERROR);
        }
        if (ex instanceof InvalidProcessorPasswordChangeException) {
            return new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    List.of(
                            new FieldErrorDetail(
                                    "processorPassword",
                                    FieldErrorCode.INVALID_VALUE.name(),
                                    "Cannot be provided when clearProcessorPassword is true"),
                            new FieldErrorDetail(
                                    "clearProcessorPassword",
                                    FieldErrorCode.INVALID_VALUE.name(),
                                    "Cannot be true when processorPassword is provided")));
        }
        return ex;
    }
}
