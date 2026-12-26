/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { PendingCountResponse } from '../../models/pending-count-response';

export interface PendingCount$Params {
}

export function pendingCount(http: HttpClient, rootUrl: string, params?: PendingCount$Params, context?: HttpContext): Observable<StrictHttpResponse<PendingCountResponse>> {
  const rb = new RequestBuilder(rootUrl, pendingCount.PATH, 'get');
  if (params) {
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<PendingCountResponse>;
    })
  );
}

pendingCount.PATH = '/api/v1/users/pending-count';
