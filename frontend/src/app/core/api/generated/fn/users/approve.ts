/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { ApproveUserRequest } from '../../models/approve-user-request';
import { UserDetailResponse } from '../../models/user-detail-response';

export interface Approve$Params {
  id: number;

/**
 * Valor plano de la cookie XSRF-TOKEN (sin ofuscación XOR)
 */
  'X-XSRF-TOKEN': string;
      body: ApproveUserRequest
}

export function approve(http: HttpClient, rootUrl: string, params: Approve$Params, context?: HttpContext): Observable<StrictHttpResponse<UserDetailResponse>> {
  const rb = new RequestBuilder(rootUrl, approve.PATH, 'post');
  if (params) {
    rb.path('id', params.id, {});
    rb.header('X-XSRF-TOKEN', params['X-XSRF-TOKEN'], {});
    rb.body(params.body, 'application/json');
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<UserDetailResponse>;
    })
  );
}

approve.PATH = '/api/v1/users/{id}/approve';
