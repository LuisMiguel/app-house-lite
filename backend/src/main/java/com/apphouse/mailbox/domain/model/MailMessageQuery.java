package com.apphouse.mailbox.domain.model;

/**
 * Consulta de listado de mensajes de Gmail con búsqueda libre, límite y token de página.
 */
public record MailMessageQuery(String search, int maxResults, String pageToken) {

    public MailMessageQuery {
        if (maxResults < 1) {
            throw new IllegalArgumentException("maxResults must be greater than or equal to 1");
        }
    }
}
