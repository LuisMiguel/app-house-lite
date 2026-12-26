/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { MailFilterRunResponse } from '../../models/mail-filter-run-response';

export interface Reprocess$Params {
  id: number;
  all?: boolean;

/**
 * Valor plano de la cookie XSRF-TOKEN (sin ofuscación XOR)
 */
  'X-XSRF-TOKEN': string;
}

export function reprocess(http: HttpClient, rootUrl: string, params: Reprocess$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterRunResponse>> {
  const rb = new RequestBuilder(rootUrl, reprocess.PATH, 'post');
  if (params) {
    rb.path('id', params.id, {});
    rb.query('all', params.all, {});
    rb.header('X-XSRF-TOKEN', params['X-XSRF-TOKEN'], {});
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<MailFilterRunResponse>;
    })
  );
}

reprocess.PATH = '/api/v1/mail-filters/{id}/reprocess';
