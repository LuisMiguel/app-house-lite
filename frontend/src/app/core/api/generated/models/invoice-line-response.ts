/* tslint:disable */
/* eslint-disable */
export interface InvoiceLineResponse {
  amount?: number;
  concept?: string;
  discountPercent?: number;
  id?: number;
  invoiceId?: number;

  /**
   * Tipo estable de línea
   */
  lineType?: string;
  periodEndDate?: string;
  quantity?: number;
  sortOrder?: number;
  unit?: string;
  unitPrice?: number;
}
