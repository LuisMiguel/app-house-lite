/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { CreateMailAccountRequest } from '../../models/create-mail-account-request';
import { MailAccountResponse } from '../../models/mail-account-response';

export interface Create$Params {

/**
 * Valor plano de la cookie XSRF-TOKEN (sin ofuscación XOR)
 */
  'X-XSRF-TOKEN': string;
      body: CreateMailAccountRequest
}

export function create(http: HttpClient, rootUrl: string, params: Create$Params, context?: HttpContext): Observable<StrictHttpResponse<MailAccountResponse>> {
  const rb = new RequestBuilder(rootUrl, create.PATH, 'post');
  if (params) {
    rb.header('X-XSRF-TOKEN', params['X-XSRF-TOKEN'], {});
    rb.body(params.body, 'application/json');
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<MailAccountResponse>;
    })
  );
}

create.PATH = '/api/v1/mailbox/accounts';
