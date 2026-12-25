package com.apphouse.mailbox.domain.model;

/**
 * Parámetros de paginación del listado de cuentas de correo: {@code page >= 0} y
 * {@code 1 <= size <= 100}.
 */
public record MailAccountQuery(int page, int size) {

    public static final int MAX_PAGE_SIZE = 100;

    public MailAccountQuery {
        if (page < 0) {
            throw new IllegalArgumentException("page must be greater than or equal to 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }
}
