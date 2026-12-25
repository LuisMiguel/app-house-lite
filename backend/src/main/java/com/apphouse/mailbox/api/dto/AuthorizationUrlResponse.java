package com.apphouse.mailbox.api.dto;

/**
 * URL de autorización de Google devuelta por {@code POST /api/v1/mailbox/accounts/{id}/authorize}.
 */
public record AuthorizationUrlResponse(String authorizationUrl) {
}
