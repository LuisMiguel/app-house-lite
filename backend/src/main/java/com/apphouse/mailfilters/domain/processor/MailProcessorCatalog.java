package com.apphouse.mailfilters.domain.processor;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Catálogo de procesadores registrados indexado por código estable. Detecta códigos nulos, vacíos
 * o duplicados y falla con {@link IllegalStateException} al construirse, lo que hace fallar el
 * arranque del contexto si dos procesadores comparten código. Java puro.
 */
public class MailProcessorCatalog {

    private final Map<String, MailProcessor> processors;

    public MailProcessorCatalog(List<MailProcessor> processors) {
        if (processors == null) {
            throw new IllegalStateException("Mail processor catalog requires a processor list");
        }
        Map<String, MailProcessor> byCode = new LinkedHashMap<>();
        for (MailProcessor processor : processors) {
            if (processor == null) {
                throw new IllegalStateException(
                        "Mail processor catalog must not contain null processors");
            }
            String code = processor.getCode();
            if (code == null || code.isBlank()) {
                throw new IllegalStateException("Mail processor code must not be blank");
            }
            if (byCode.putIfAbsent(code, processor) != null) {
                throw new IllegalStateException("Duplicate mail processor code: " + code);
            }
        }
        this.processors = Collections.unmodifiableMap(byCode);
    }

    public Optional<MailProcessor> findByCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(processors.get(code));
    }

    public List<String> codes() {
        return processors.keySet().stream().sorted().toList();
    }

    public boolean contains(String code) {
        return code != null && processors.containsKey(code);
    }
}
