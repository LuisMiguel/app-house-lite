/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { MailMessagePageResponse } from '../../models/mail-message-page-response';

export interface ListMessages$Params {
  id: number;
  page?: number;
  size?: number;

/**
 * Filtra por remitente; contiene, sin distinguir mayúsculas
 */
  sender?: string;

/**
 * Filtra por asunto; contiene, sin distinguir mayúsculas
 */
  subject?: string;

/**
 * Fecha/hora mínima inclusiva de recepción en ISO-8601
 */
  from?: string;

/**
 * Fecha/hora máxima inclusiva de recepción en ISO-8601
 */
  to?: string;
}

export function listMessages(http: HttpClient, rootUrl: string, params: ListMessages$Params, context?: HttpContext): Observable<StrictHttpResponse<MailMessagePageResponse>> {
  const rb = new RequestBuilder(rootUrl, listMessages.PATH, 'get');
  if (params) {
    rb.path('id', params.id, {});
    rb.query('page', params.page, {});
    rb.query('size', params.size, {});
    rb.query('sender', params.sender, {});
    rb.query('subject', params.subject, {});
    rb.query('from', params.from, {});
    rb.query('to', params.to, {});
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<MailMessagePageResponse>;
    })
  );
}

listMessages.PATH = '/api/v1/mailbox/accounts/{id}/messages';
