/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { MailFilterAccountOptionResponse } from '../../models/mail-filter-account-option-response';

export interface Accounts$Params {
}

export function accounts(http: HttpClient, rootUrl: string, params?: Accounts$Params, context?: HttpContext): Observable<StrictHttpResponse<Array<MailFilterAccountOptionResponse>>> {
  const rb = new RequestBuilder(rootUrl, accounts.PATH, 'get');
  if (params) {
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<Array<MailFilterAccountOptionResponse>>;
    })
  );
}

accounts.PATH = '/api/v1/mail-filters/accounts';
