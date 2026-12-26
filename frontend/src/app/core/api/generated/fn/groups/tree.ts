/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';

import { GroupTreeNodeResponse } from '../../models/group-tree-node-response';

export interface Tree$Params {
}

export function tree(http: HttpClient, rootUrl: string, params?: Tree$Params, context?: HttpContext): Observable<StrictHttpResponse<Array<GroupTreeNodeResponse>>> {
  const rb = new RequestBuilder(rootUrl, tree.PATH, 'get');
  if (params) {
  }

  return http.request(
    rb.build({ responseType: 'json', accept: 'application/json', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<Array<GroupTreeNodeResponse>>;
    })
  );
}

tree.PATH = '/api/v1/groups/tree';
