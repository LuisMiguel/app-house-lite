/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { AuditLogPageResponse } from '../../models/audit-log-page-response';

export interface List5$Params {

/**
 * Filtra por identificador del actor
 */
  userId?: number;

/**
 * Código exacto de acción de auditoría
 */
  action?: string;

/**
 * Fecha/hora mínima inclusiva en ISO-8601
 */
  from?: string;

/**
 * Fecha/hora máxima inclusiva en ISO-8601
 */
  to?: string;
  page?: number;
  size?: number;
}

export function list5(http: HttpClient, rootUrl: string, params?: List5$Params, context?: HttpContext): Observable<StrictHttpResponse<AuditLogPageResponse>> {
  const rb = new RequestBuilder(rootUrl, list5.PATH, 'get');
  if (params) {
    rb.query('userId', params.userId, {});
    rb.query('action', params.action, {});
    rb.query('from', params.from, {});
    rb.query('to', params.to, {});
    rb.query('page', params.page, {});
    rb.query('size', params.size, {});
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<AuditLogPageResponse>;
    })
  );
}

list5.PATH = '/api/v1/audit-logs';
