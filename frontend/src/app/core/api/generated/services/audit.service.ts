/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';

import { BaseService } from '../base-service';
import { ApiConfiguration } from '../api-configuration';
import { StrictHttpResponse } from '../strict-http-response';

import { AccessLogPageResponse } from '../models/access-log-page-response';
import { AuditLogPageResponse } from '../models/audit-log-page-response';
import { list5 } from '../fn/audit/list-5';
import { List5$Params } from '../fn/audit/list-5';
import { list6 } from '../fn/audit/list-6';
import { List6$Params } from '../fn/audit/list-6';

@Injectable({ providedIn: 'root' })
export class AuditService extends BaseService {
  constructor(config: ApiConfiguration, http: HttpClient) {
    super(config, http);
  }

  /** Path part for operation `list5()` */
  static readonly List5Path = '/api/v1/audit-logs';

  /**
   * Consultar registros de auditoría.
   *
   * Devuelve los registros de auditoría paginados y ordenados por fecha e id descendentes. Admiten filtros opcionales por actor (userId), código de acción exacto y rango inclusivo de fechas ISO-8601. Requiere rol READER o ADMIN sobre el módulo 'access-logs'; cada actor solo ve los registros cuyo grupo está en su subárbol y los registros sin grupo solo los ve el alcance que incluye la raíz.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `list5()` instead.
   *
   * This method doesn't expect any request body.
   */
  list5$Response(params?: List5$Params, context?: HttpContext): Observable<StrictHttpResponse<AuditLogPageResponse>> {
    return list5(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar registros de auditoría.
   *
   * Devuelve los registros de auditoría paginados y ordenados por fecha e id descendentes. Admiten filtros opcionales por actor (userId), código de acción exacto y rango inclusivo de fechas ISO-8601. Requiere rol READER o ADMIN sobre el módulo 'access-logs'; cada actor solo ve los registros cuyo grupo está en su subárbol y los registros sin grupo solo los ve el alcance que incluye la raíz.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `list5$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  list5(params?: List5$Params, context?: HttpContext): Observable<AuditLogPageResponse> {
    return this.list5$Response(params, context).pipe(
      map((r: StrictHttpResponse<AuditLogPageResponse>): AuditLogPageResponse => r.body)
    );
  }

  /** Path part for operation `list6()` */
  static readonly List6Path = '/api/v1/access-logs';

  /**
   * Consultar eventos de acceso.
   *
   * Devuelve los eventos de acceso paginados y ordenados por fecha e id descendentes. Admiten filtros opcionales por usuario, tipo de evento y rango inclusivo de fechas ISO-8601. Requiere rol READER o ADMIN sobre el módulo 'access-logs'; cada actor solo ve los eventos de usuarios de su subárbol actual; los eventos sin usuario o de usuarios sin grupo solo los ve el alcance que incluye la raíz.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `list6()` instead.
   *
   * This method doesn't expect any request body.
   */
  list6$Response(params?: List6$Params, context?: HttpContext): Observable<StrictHttpResponse<AccessLogPageResponse>> {
    return list6(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar eventos de acceso.
   *
   * Devuelve los eventos de acceso paginados y ordenados por fecha e id descendentes. Admiten filtros opcionales por usuario, tipo de evento y rango inclusivo de fechas ISO-8601. Requiere rol READER o ADMIN sobre el módulo 'access-logs'; cada actor solo ve los eventos de usuarios de su subárbol actual; los eventos sin usuario o de usuarios sin grupo solo los ve el alcance que incluye la raíz.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `list6$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  list6(params?: List6$Params, context?: HttpContext): Observable<AccessLogPageResponse> {
    return this.list6$Response(params, context).pipe(
      map((r: StrictHttpResponse<AccessLogPageResponse>): AccessLogPageResponse => r.body)
    );
  }

}
