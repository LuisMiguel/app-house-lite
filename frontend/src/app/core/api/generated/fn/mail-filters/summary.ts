/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { MailFilterSummaryResponse } from '../../models/mail-filter-summary-response';

export interface Summary$Params {
  id: number;
}

export function summary(http: HttpClient, rootUrl: string, params: Summary$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterSummaryResponse>> {
  const rb = new RequestBuilder(rootUrl, summary.PATH, 'get');
  if (params) {
    rb.path('id', params.id, {});
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<MailFilterSummaryResponse>;
    })
  );
}

summary.PATH = '/api/v1/mail-filters/{id}/summary';
