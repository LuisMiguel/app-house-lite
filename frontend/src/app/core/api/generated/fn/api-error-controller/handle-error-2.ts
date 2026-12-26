/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { ErrorResponse } from '../../models/error-response';

export interface HandleError2$Params {
}

export function handleError2(http: HttpClient, rootUrl: string, params?: HandleError2$Params, context?: HttpContext): Observable<StrictHttpResponse<ErrorResponse>> {
  const rb = new RequestBuilder(rootUrl, handleError2.PATH, 'put');
  if (params) {
  }

  return http.request(
    rb.build({ responseType: 'blob', accept: '*/*', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<ErrorResponse>;
    })
  );
}

handleError2.PATH = '/error';
