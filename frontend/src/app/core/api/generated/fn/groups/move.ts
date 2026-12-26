/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { GroupResponse } from '../../models/group-response';
import { MoveGroupRequest } from '../../models/move-group-request';

export interface Move$Params {
  id: number;

/**
 * Valor plano de la cookie XSRF-TOKEN (sin ofuscación XOR)
 */
  'X-XSRF-TOKEN': string;
      body: MoveGroupRequest
}

export function move(http: HttpClient, rootUrl: string, params: Move$Params, context?: HttpContext): Observable<StrictHttpResponse<GroupResponse>> {
  const rb = new RequestBuilder(rootUrl, move.PATH, 'put');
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
      return r as StrictHttpResponse<GroupResponse>;
    })
  );
}

move.PATH = '/api/v1/groups/{id}/parent';
