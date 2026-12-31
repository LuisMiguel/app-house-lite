/* tslint:disable */
/* eslint-disable */
import { InvoiceSummaryResponse } from '../models/invoice-summary-response';
export interface InvoicePageResponse {
  content?: Array<InvoiceSummaryResponse>;
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}
