package com.apphouse.invoices.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.apphouse.authorization.domain.model.AccessScope;
import com.apphouse.authorization.domain.model.AuthenticationRequiredException;
import com.apphouse.authorization.domain.model.AuthorizationContext;
import com.apphouse.authorization.domain.model.ModuleInaccessibleException;
import com.apphouse.authorization.domain.model.ScopeType;
import com.apphouse.authorization.domain.model.ScopeViolationException;
import com.apphouse.authorization.domain.port.in.AuthorizationUseCase;
import com.apphouse.invoices.domain.model.Invoice;
import com.apphouse.invoices.domain.model.InvoiceDetail;
import com.apphouse.invoices.domain.model.InvoiceNotFoundException;
import com.apphouse.invoices.domain.model.InvoicePage;
import com.apphouse.invoices.domain.model.InvoiceQuery;
import com.apphouse.invoices.domain.model.InvoiceSupplier;
import com.apphouse.invoices.domain.model.InvoiceType;
import com.apphouse.invoices.domain.port.out.InvoiceRepository;
import com.apphouse.users.domain.model.ModuleRole;
import com.apphouse.users.domain.model.User;
import com.apphouse.users.domain.model.UserStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class InvoiceQueryServiceTest {

    private static final String ACTOR = "reader@example.com";
    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");

    private final InvoiceRepository repository = mock(InvoiceRepository.class);
    private final AuthorizationUseCase authorization = mock(AuthorizationUseCase.class);
    private final InvoiceQueryService service = new InvoiceQueryService(repository, authorization);
    private final AuthorizationContext context = context(ModuleRole.READER);

    @Test
    void listAuthorizesInvoicesModuleScopeAndQueriesVisibleGroups() {
        InvoiceQuery query = new InvoiceQuery(0, 20, "iberdrola", "fact", "doc-1", null, null);
        InvoicePage page = new InvoicePage(List.of(invoice(1L, 99L)), 0, 20, 1, 1);
        given(authorization.authorizeModule(ACTOR, "invoices")).willReturn(context);
        given(repository.findPage(Set.of(10L, 11L), query)).willReturn(page);

        InvoicePage result = service.listInvoices(ACTOR, query);

        assertThat(result).isSameAs(page);
        verify(authorization).requireScopeAvailable(context);
    }

    @Test
    void listAllowsAdminRoleAndRejectsNullQuery() {
        InvoiceQuery query = new InvoiceQuery(0, 20, null, null, null, null, null);
        AuthorizationContext adminContext = context(ModuleRole.ADMIN);
        given(authorization.authorizeModule(ACTOR, "invoices")).willReturn(adminContext);
        given(repository.findPage(Set.of(10L, 11L), query))
                .willReturn(new InvoicePage(List.of(), 0, 20, 0, 0));

        assertThat(service.listInvoices(ACTOR, query).content()).isEmpty();
        assertThatThrownBy(() -> service.listInvoices(ACTOR, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void listPropagatesAuthorizationAndScopeFailuresWithoutQuerying() {
        given(authorization.authorizeModule(ACTOR, "invoices"))
                .willThrow(new AuthenticationRequiredException("auth"));
        assertThatThrownBy(() -> service.listInvoices(
                ACTOR, new InvoiceQuery(0, 20, null, null, null, null, null)))
                .isInstanceOf(AuthenticationRequiredException.class);

        willThrow(new ModuleInaccessibleException("module"))
                .given(authorization).authorizeModule(ACTOR, "invoices");
        assertThatThrownBy(() -> service.listInvoices(
                ACTOR, new InvoiceQuery(0, 20, null, null, null, null, null)))
                .isInstanceOf(ModuleInaccessibleException.class);

        willReturn(context).given(authorization).authorizeModule(ACTOR, "invoices");
        doThrow(new ScopeViolationException("scope"))
                .when(authorization).requireScopeAvailable(context);
        assertThatThrownBy(() -> service.listInvoices(
                ACTOR, new InvoiceQuery(0, 20, null, null, null, null, null)))
                .isInstanceOf(ScopeViolationException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void detailAuthorizesScopeOnOwnerGroupAndReturnsDetail() {
        Invoice invoice = invoice(5L, 11L);
        InvoiceDetail detail = new InvoiceDetail(invoice, List.of());
        given(authorization.authorizeModule(ACTOR, "invoices")).willReturn(context);
        given(repository.findById(5L)).willReturn(Optional.of(detail));

        InvoiceDetail result = service.getInvoice(ACTOR, 5L);

        assertThat(result).isSameAs(detail);
        verify(authorization).requireScopeAvailable(context);
        verify(authorization).requireElementInScope(context, 11L);
    }

    @Test
    void detailThrowsNotFoundWhenMissingNullIdOrOutOfScope() {
        given(authorization.authorizeModule(ACTOR, "invoices")).willReturn(context);
        given(repository.findById(404L)).willReturn(Optional.empty());
        assertThatThrownBy(() -> service.getInvoice(ACTOR, 404L))
                .isInstanceOf(InvoiceNotFoundException.class);
        assertThatThrownBy(() -> service.getInvoice(ACTOR, null))
                .isInstanceOf(InvoiceNotFoundException.class);

        InvoiceDetail detail = new InvoiceDetail(invoice(5L, 99L), List.of());
        given(repository.findById(5L)).willReturn(Optional.of(detail));
        doThrow(new ScopeViolationException("scope"))
                .when(authorization).requireElementInScope(context, 99L);
        assertThatThrownBy(() -> service.getInvoice(ACTOR, 5L))
                .isInstanceOf(ScopeViolationException.class);
    }

    @Test
    void rejectsNullCollaborators() {
        assertThatThrownBy(() -> new InvoiceQueryService(null, authorization))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new InvoiceQueryService(repository, null))
                .isInstanceOf(NullPointerException.class);
    }

    private static AuthorizationContext context(ModuleRole role) {
        User actor = new User(
                1L, ACTOR, "Reader", "User", UserStatus.APPROVED, 10L, NOW, NOW, null, 0);
        return new AuthorizationContext(
                actor, role, ScopeType.GROUP_SUBTREE, new AccessScope(Set.of(10L, 11L), false));
    }

    private static Invoice invoice(Long id, Long ownerGroupId) {
        return new Invoice(
                id,
                ownerGroupId,
                InvoiceSupplier.IBERDROLA,
                InvoiceType.ELECTRICITY,
                "INV-1",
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
