package com.apphouse.invoices.domain.port.out;

import com.apphouse.invoices.domain.model.PdfReadResult;

/**
 * Puerto de extracción de texto de un PDF. La contraseña es opcional (nula si no se intenta con
 * contraseña). El resultado es tipado y nunca expone el contenido en caso de error. Java puro.
 */
public interface PdfDocumentReader {

    PdfReadResult read(byte[] content, String password);
}
