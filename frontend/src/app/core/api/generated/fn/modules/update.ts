/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { ModuleResponse } from '../../models/module-response';
import { UpdateModuleRequest } from '../../models/update-module-request';

export interface Update$Params {
  code: string;

/**
 * Valor plano de la cookie XSRF-TOKEN (sin ofuscación XOR)
 */
  'X-XSRF-TOKEN': string;
      body: UpdateModuleRequest
}

export function update(http: HttpClient, rootUrl: string, params: Update$Params, context?: HttpContext): Observable<StrictHttpResponse<ModuleResponse>> {
  const rb = new RequestBuilder(rootUrl, update.PATH, 'put');
  if (params) {
    rb.path('code', params.code, {});
    rb.header('X-XSRF-TOKEN', params['X-XSRF-TOKEN'], {});
    rb.body(params.body, 'application/json');
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<ModuleResponse>;
    })
  );
}

update.PATH = '/api/v1/modules/{code}';
