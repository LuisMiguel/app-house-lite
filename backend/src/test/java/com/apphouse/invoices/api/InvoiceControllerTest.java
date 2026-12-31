package com.apphouse.invoices.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.invoices.api.dto.InvoiceDetailResponse;
import com.apphouse.invoices.api.dto.InvoicePageResponse;
import com.apphouse.invoices.api.mapper.InvoiceApiMapper;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDetail;
import com.apphouse.invoices.domain.model.InvoiceNotFoundException;
import com.apphouse.invoices.domain.model.InvoicePage;
import com.apphouse.invoices.domain.model.InvoiceQuery;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.port.in.InvoiceQueryUseCase;
import com.apphouse.shared.api.error.ApiException;
import com.apphouse.shared.api.error.ErrorCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;

class InvoiceControllerTest {

    private static final String ACTOR = "reader@example.com";
    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");

    private final InvoiceQueryUseCase useCase = mock(InvoiceQueryUseCase.class);
    private final InvoiceApiMapper mapper = new InvoiceApiMapper();
    private final InvoiceController controller = new InvoiceController(useCase, mapper);
    private final Authentication authentication = authentication(ACTOR);

    @Test
    void listBuildsQueryWithDefaultsFiltersAndDatesAndMapsPage() {
        Invoice invoice = invoice(5L);
        given(useCase.listInvoices(
                org.mockito.ArgumentMatchers.eq(ACTOR),
                org.mockito.ArgumentMatchers.any(InvoiceQuery.class)))
                .willReturn(new InvoicePage(List.of(invoice), 1, 10, 11, 2));

        InvoicePageResponse response = controller.list(
                1, 10, "iberdrola", "fact", "doc-1", "2026-01-01", "2026-12-31", authentication);

        ArgumentCaptor<InvoiceQuery> captor = ArgumentCaptor.forClass(InvoiceQuery.class);
        verify(useCase).listInvoices(org.mockito.ArgumentMatchers.eq(ACTOR), captor.capture());
        InvoiceQuery query = captor.getValue();
        assertThat(query.page()).isEqualTo(1);
        assertThat(query.size()).isEqualTo(10);
        assertThat(query.supplier()).isEqualTo("IBERDROLA");
        assertThat(query.invoiceNumber()).isEqualTo("FACT");
        assertThat(query.documentNumber()).isEqualTo("DOC-1");
        assertThat(query.from()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(query.to()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.content()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(5L);
            assertThat(item.supplierCode()).isEqualTo("IBERDROLA");
        });

        given(useCase.listInvoices(
                org.mockito.ArgumentMatchers.eq(ACTOR),
                org.mockito.ArgumentMatchers.any(InvoiceQuery.class)))
                .willReturn(new InvoicePage(List.of(), 0, 20, 0, 0));
        assertThat(controller.list(
                0, 20, null, null, null, "  ", null, authentication).content())
                .isEmpty();
    }

    @Test
    void getReturnsMappedDetail() {
        InvoiceDetail detail = new InvoiceDetail(invoice(5L), List.of());
        given(useCase.getInvoice(ACTOR, 5L)).willReturn(detail);

        InvoiceDetailResponse response = controller.get(5L, authentication);

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.invoiceNumber()).isEqualTo("INV-1");
        assertThat(response.lines()).isEmpty();
    }

    @Test
    void rejectsInvalidDatesAndDateRangeAsValidationError() {
        assertThatThrownBy(() -> controller.list(
                0, 20, null, null, null, "2026-13-40", null, authentication))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.errorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                    assertThat(ex.fieldErrors()).singleElement()
                            .satisfies(field -> assertThat(field.field()).isEqualTo("from"));
                });
        assertThatThrownBy(() -> controller.list(
                0, 20, null, null, null, null, "no-es-fecha", authentication))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.errorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                    assertThat(ex.fieldErrors()).singleElement()
                            .satisfies(field -> assertThat(field.field()).isEqualTo("to"));
                });
        given(useCase.listInvoices(
                org.mockito.ArgumentMatchers.eq(ACTOR),
                org.mockito.ArgumentMatchers.any(InvoiceQuery.class)))
                .willThrow(new IllegalArgumentException("from after to"));
        assertThatThrownBy(() -> controller.list(
                0, 20, null, null, null, "2026-12-31", "2026-01-01", authentication))
                .isInstanceOfSatisfying(ApiException.class, ex ->
                        assertThat(ex.errorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
        assertThatThrownBy(() -> controller.list(
                0, 20, null, null, "x".repeat(65), null, null, authentication))
                .isInstanceOfSatisfying(ApiException.class, ex ->
                        assertThat(ex.errorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void translatesAuthorizationNotFoundAndDomainExceptions() {
        given(useCase.listInvoices(
                org.mockito.ArgumentMatchers.eq(ACTOR),
                org.mockito.ArgumentMatchers.any(InvoiceQuery.class)))
                .willThrow(new AuthenticationRequiredException("auth"));
        assertThatThrownBy(() -> controller.list(
                0, 20, null, null, null, null, null, authentication))
                .isInstanceOf(InsufficientAuthenticationException.class);

        given(useCase.listInvoices(
                org.mockito.ArgumentMatchers.eq(ACTOR),
                org.mockito.ArgumentMatchers.any(InvoiceQuery.class)))
                .willThrow(new ModuleInaccessibleException("module"));
        assertThatThrownBy(() -> controller.list(
                0, 20, null, null, null, null, null, authentication))
                .isInstanceOfSatisfying(ApiException.class, ex ->
                        assertThat(ex.errorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));

        given(useCase.getInvoice(ACTOR, 5L)).willThrow(new ScopeViolationException("scope"));
        assertThatThrownBy(() -> controller.get(5L, authentication))
                .isInstanceOfSatisfying(ApiException.class, ex ->
                        assertThat(ex.errorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));

        given(useCase.getInvoice(ACTOR, 6L))
                .willThrow(new InvoiceNotFoundException("missing"));
        assertThatThrownBy(() -> controller.get(6L, authentication))
                .isInstanceOfSatisfying(ApiException.class, ex ->
                        assertThat(ex.errorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));

        given(useCase.getInvoice(ACTOR, 7L))
                .willThrow(new IllegalStateException("unexpected"));
        assertThatThrownBy(() -> controller.get(7L, authentication))
                .isInstanceOf(IllegalStateException.class);
    }

    private static Authentication authentication(String name) {
        Authentication authentication = mock(Authentication.class);
        given(authentication.getName()).willReturn(name);
        return authentication;
    }

    private static Invoice invoice(Long id) {
        return new Invoice(
                id,
                99L,
                InvoiceSupplier.IBERDROLA,
                InvoiceType.ELECTRICITY,
                "INV-1",
                "DOC-1",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                LocalDate.of(2026, 11, 25),
                null,
                null,
                null,
                null,
                null,
                null,
                new BigDecimal("65.07"),
                null,
                "EUR",
                1L,
                2L,
                3L,
                NOW);
    }
}
