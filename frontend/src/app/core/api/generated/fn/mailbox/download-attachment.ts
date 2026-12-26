/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext, HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { filter, map } from 'rxjs/operators';
import { StrictHttpResponse } from '../../strict-http-response';
import { RequestBuilder } from '../../request-builder';


export interface DownloadAttachment$Params {
  id: number;

/**
 * Valor plano de la cookie XSRF-TOKEN (sin ofuscación XOR)
 */
  'X-XSRF-TOKEN': string;
}

export function downloadAttachment(http: HttpClient, rootUrl: string, params: DownloadAttachment$Params, context?: HttpContext): Observable<StrictHttpResponse<Blob>> {
  const rb = new RequestBuilder(rootUrl, downloadAttachment.PATH, 'post');
  if (params) {
    rb.path('id', params.id, {});
    rb.header('X-XSRF-TOKEN', params['X-XSRF-TOKEN'], {});
  }

  return http.request(
    rb.build({ responseType: 'blob', accept: 'application/octet-stream', context })
  ).pipe(
    filter((r: any): r is HttpResponse<any> => r instanceof HttpResponse),
    map((r: HttpResponse<any>) => {
      return r as StrictHttpResponse<Blob>;
    })
  );
}

downloadAttachment.PATH = '/api/v1/mailbox/attachments/{id}/download';
