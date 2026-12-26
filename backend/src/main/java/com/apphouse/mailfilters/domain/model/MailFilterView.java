package com.apphouse.mailfilters.domain.model;

/**
 * Vista de un filtro de correo junto al grupo propietario de su cuenta, necesario para exponer el
 * alcance en las respuestas de la API sin almacenar el grupo en el filtro.
 */
public record MailFilterView(MailFilter filter, Long groupId) {

    public MailFilterView {
        if (filter == null) {
            throw new IllegalArgumentException("Mail filter view requires a filter");
        }
        if (groupId == null) {
            throw new IllegalArgumentException("Mail filter view requires an owner group");
        }
    }
}
