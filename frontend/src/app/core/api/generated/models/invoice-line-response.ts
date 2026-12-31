/* tslint:disable */
/* eslint-disable */
export interface InvoiceLineResponse {
  amount?: number;
  concept?: string;
  discountPercent?: number;
  id?: number;
  invoiceId?: number;

  /**
   * Límite del bloque de consumo, si aplica
   */
  limitQuantity?: number;

  /**
   * Tipo estable de línea
   */
  lineType?: string;
  periodEndDate?: string;
  quantity?: number;
  sortOrder?: number;

  /**
   * Base imponible de la línea, si aplica
   */
  taxBaseAmount?: number;

  /**
   * Importe total de la línea con IVA, si aplica
   */
  totalAmount?: number;
  unit?: string;
  unitPrice?: number;

  /**
   * Importe de IVA de la línea, si aplica
   */
  vatAmount?: number;

  /**
   * Tipo de IVA en porcentaje; 0 indica exento
   */
  vatRate?: number;
}
