package com.apphouse.mailfilters.domain.port.out;

import java.util.Map;
import java.util.Set;

/**
 * Puerto de salida para resolver nombres de grupo visibles por identificador sin acoplar el
 * dominio de filtros al dominio de grupos.
 */
public interface GroupNameLookup {

    /**
     * Resuelve nombres para los grupos indicados. Los grupos no encontrados se omiten del mapa.
     */
    Map<Long, String> findNamesByIds(Set<Long> groupIds);
}
