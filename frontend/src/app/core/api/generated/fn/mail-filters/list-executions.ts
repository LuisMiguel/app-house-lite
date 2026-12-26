/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { MailFilterExecutionPageResponse } from '../../models/mail-filter-execution-page-response';

export interface ListExecutions$Params {
  id: number;
  status?: string;
  page?: number;
  size?: number;
}

export function listExecutions(http: HttpClient, rootUrl: string, params: ListExecutions$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterExecutionPageResponse>> {
  const rb = new RequestBuilder(rootUrl, listExecutions.PATH, 'get');
  if (params) {
    rb.path('id', params.id, {});
    rb.query('status', params.status, {});
    rb.query('page', params.page, {});
    rb.query('size', params.size, {});
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<MailFilterExecutionPageResponse>;
    })
  );
}

listExecutions.PATH = '/api/v1/mail-filters/{id}/executions';
