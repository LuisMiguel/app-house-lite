package com.apphouse.mailfilters.domain.model;

/**
 * Consulta paginada de filtros visibles con filtros opcionales por cuenta y estado activo.
 */
public record MailFilterQuery(Long accountId, Boolean active, int page, int size) {

    public static final int MAX_PAGE_SIZE = 100;

    public MailFilterQuery {
        if (page < 0) {
            throw new IllegalArgumentException("Mail filter query page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Mail filter query size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }
}
