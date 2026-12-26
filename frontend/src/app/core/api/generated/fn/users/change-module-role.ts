/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { UpdateUserModuleRoleRequest } from '../../models/update-user-module-role-request';
import { UserDetailResponse } from '../../models/user-detail-response';

export interface ChangeModuleRole$Params {
  id: number;
  moduleCode: string;

/**
 * Valor plano de la cookie XSRF-TOKEN (sin ofuscación XOR)
 */
  'X-XSRF-TOKEN': string;
      body: UpdateUserModuleRoleRequest
}

export function changeModuleRole(http: HttpClient, rootUrl: string, params: ChangeModuleRole$Params, context?: HttpContext): Observable<StrictHttpResponse<UserDetailResponse>> {
  const rb = new RequestBuilder(rootUrl, changeModuleRole.PATH, 'put');
  if (params) {
    rb.path('id', params.id, {});
    rb.path('moduleCode', params.moduleCode, {});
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

changeModuleRole.PATH = '/api/v1/users/{id}/modules/{moduleCode}/role';
