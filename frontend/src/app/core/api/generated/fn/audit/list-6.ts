/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { AccessLogPageResponse } from '../../models/access-log-page-response';

export interface List6$Params {

/**
 * Filtra por identificador de usuario registrado
 */
  userId?: number;

/**
 * Tipo de evento de acceso exacto
 */
  type?: string;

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

export function list6(http: HttpClient, rootUrl: string, params?: List6$Params, context?: HttpContext): Observable<StrictHttpResponse<AccessLogPageResponse>> {
  const rb = new RequestBuilder(rootUrl, list6.PATH, 'get');
  if (params) {
    rb.query('userId', params.userId, {});
    rb.query('type', params.type, {});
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
      return r as StrictHttpResponse<AccessLogPageResponse>;
    })
  );
}

list6.PATH = '/api/v1/access-logs';
