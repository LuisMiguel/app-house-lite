package com.apphouse.mailfilters.domain.model;

/**
 * Proyección de solo lectura de una cuenta de correo utilizable como destino de un filtro: id,
 * nombre, grupo propietario y nombre del grupo si se resuelve. Nunca incluye email, token ni
 * estado.
 */
public record MailFilterAccountOption(Long id, String name, Long groupId, String groupName) {

    public MailFilterAccountOption {
        if (id == null) {
            throw new IllegalArgumentException("Mail filter account option requires an id");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Mail filter account option requires a non-blank name");
        }
        if (groupId == null) {
            throw new IllegalArgumentException("Mail filter account option requires a group");
        }
        groupName = groupName == null || groupName.isBlank() ? null : groupName;
    }
}
