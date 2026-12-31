/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { InvoicePageResponse } from '../../models/invoice-page-response';

export interface List5$Params {
  page?: number;
  size?: number;
  supplier?: string;
  invoiceNumber?: string;
  documentNumber?: string;
  from?: string;
  to?: string;
}

export function list5(http: HttpClient, rootUrl: string, params?: List5$Params, context?: HttpContext): Observable<StrictHttpResponse<InvoicePageResponse>> {
  const rb = new RequestBuilder(rootUrl, list5.PATH, 'get');
  if (params) {
    rb.query('page', params.page, {});
    rb.query('size', params.size, {});
    rb.query('supplier', params.supplier, {});
    rb.query('invoiceNumber', params.invoiceNumber, {});
    rb.query('documentNumber', params.documentNumber, {});
    rb.query('from', params.from, {});
    rb.query('to', params.to, {});
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<InvoicePageResponse>;
    })
  );
}

list5.PATH = '/api/v1/invoices';
