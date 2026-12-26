package com.apphouse.mailfilters.domain.processor;

/**
 * Punto de extensión para procesar correos que coinciden con un filtro. Las implementaciones se
 * registran como beans y forman el catálogo de procesadores. Java puro.
 *
 * <p>Contrato:</p>
 * <ul>
 *   <li>{@link #getCode()} devuelve un código estable, en mayúsculas, y no puede estar vacío ni
 *   repetirse entre procesadores.</li>
 *   <li>El procesado es <strong>idempotente</strong>: aplicar el mismo procesador al mismo correo y
 *   filtro más de una vez no produce efectos adicionales.</li>
 *   <li>Los fallos esperados se comunican devolviendo {@link ProcessingResult#failure(String)}; no
 *   se lanzan excepciones para ellos.</li>
 *   <li>El motivo de un fallo no debe incluir contenido del correo (asunto, remitente, cuerpo ni
 *   adjuntos).</li>
 * </ul>
 */
public interface MailProcessor {

    String getCode();

    ProcessingResult process(MailProcessingContext context);
}
