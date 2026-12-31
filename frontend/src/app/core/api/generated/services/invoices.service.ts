/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';

import { BaseService } from '../base-service';
import { ApiConfiguration } from '../api-configuration';
import { StrictHttpResponse } from '../strict-http-response';

import { get5 } from '../fn/invoices/get-5';
import { Get5$Params } from '../fn/invoices/get-5';
import { InvoiceDetailResponse } from '../models/invoice-detail-response';
import { InvoicePageResponse } from '../models/invoice-page-response';
import { list5 } from '../fn/invoices/list-5';
import { List5$Params } from '../fn/invoices/list-5';

@Injectable({ providedIn: 'root' })
export class InvoicesService extends BaseService {
  constructor(config: ApiConfiguration, http: HttpClient) {
    super(config, http);
  }

  /** Path part for operation `list5()` */
  static readonly List5Path = '/api/v1/invoices';

  /**
   * Listar facturas visibles.
   *
   * Devuelve las facturas del módulo en el subárbol visible del actor, ordenadas por fecha de emisión descendente y luego por id descendente. Admite filtros opcionales por proveedor, número de factura y número de documento parciales insensibles a mayúsculas y rango inclusivo de fecha de emisión. Requiere rol READER o ADMIN sobre el módulo 'invoices'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `list5()` instead.
   *
   * This method doesn't expect any request body.
   */
  list5$Response(params?: List5$Params, context?: HttpContext): Observable<StrictHttpResponse<InvoicePageResponse>> {
    return list5(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar facturas visibles.
   *
   * Devuelve las facturas del módulo en el subárbol visible del actor, ordenadas por fecha de emisión descendente y luego por id descendente. Admite filtros opcionales por proveedor, número de factura y número de documento parciales insensibles a mayúsculas y rango inclusivo de fecha de emisión. Requiere rol READER o ADMIN sobre el módulo 'invoices'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `list5$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  list5(params?: List5$Params, context?: HttpContext): Observable<InvoicePageResponse> {
    return this.list5$Response(params, context).pipe(
      map((r: StrictHttpResponse<InvoicePageResponse>): InvoicePageResponse => r.body)
    );
  }

  /** Path part for operation `get5()` */
  static readonly Get5Path = '/api/v1/invoices/{id}';

  /**
   * Consultar una factura.
   *
   * Devuelve la cabecera, las líneas ordenadas y, si existe, el detalle de agua de una factura si pertenece al subárbol visible del actor; si no existe o queda fuera responde 404. Requiere rol READER o ADMIN sobre el módulo 'invoices'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `get5()` instead.
   *
   * This method doesn't expect any request body.
   */
  get5$Response(params: Get5$Params, context?: HttpContext): Observable<StrictHttpResponse<InvoiceDetailResponse>> {
    return get5(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar una factura.
   *
   * Devuelve la cabecera, las líneas ordenadas y, si existe, el detalle de agua de una factura si pertenece al subárbol visible del actor; si no existe o queda fuera responde 404. Requiere rol READER o ADMIN sobre el módulo 'invoices'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `get5$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  get5(params: Get5$Params, context?: HttpContext): Observable<InvoiceDetailResponse> {
    return this.get5$Response(params, context).pipe(
      map((r: StrictHttpResponse<InvoiceDetailResponse>): InvoiceDetailResponse => r.body)
    );
  }

}
