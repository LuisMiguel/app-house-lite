/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';

import { BaseService } from '../base-service';
import { ApiConfiguration } from '../api-configuration';
import { StrictHttpResponse } from '../strict-http-response';

import { get } from '../fn/modules/get';
import { Get$Params } from '../fn/modules/get';
import { list4 } from '../fn/modules/list-4';
import { List4$Params } from '../fn/modules/list-4';
import { ModuleResponse } from '../models/module-response';
import { update } from '../fn/modules/update';
import { Update$Params } from '../fn/modules/update';

@Injectable({ providedIn: 'root' })
export class ModulesService extends BaseService {
  constructor(config: ApiConfiguration, http: HttpClient) {
    super(config, http);
  }

  /** Path part for operation `get()` */
  static readonly GetPath = '/api/v1/modules/{code}';

  /**
   * Consultar un módulo del catálogo.
   *
   * Devuelve el módulo indicado por su código inmutable. Requiere rol READER o ADMIN sobre el módulo 'modules'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `get()` instead.
   *
   * This method doesn't expect any request body.
   */
  get$Response(params: Get$Params, context?: HttpContext): Observable<StrictHttpResponse<ModuleResponse>> {
    return get(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar un módulo del catálogo.
   *
   * Devuelve el módulo indicado por su código inmutable. Requiere rol READER o ADMIN sobre el módulo 'modules'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `get$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  get(params: Get$Params, context?: HttpContext): Observable<ModuleResponse> {
    return this.get$Response(params, context).pipe(
      map((r: StrictHttpResponse<ModuleResponse>): ModuleResponse => r.body)
    );
  }

  /** Path part for operation `update()` */
  static readonly UpdatePath = '/api/v1/modules/{code}';

  /**
   * Modificar un módulo del catálogo.
   *
   * Modifica nombre, descripción y estado activo enviando la versión leída previamente; el código es inmutable. Requiere rol ADMIN sobre el módulo 'modules'. Los módulos del sistema no se pueden desactivar.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `update()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  update$Response(params: Update$Params, context?: HttpContext): Observable<StrictHttpResponse<ModuleResponse>> {
    return update(this.http, this.rootUrl, params, context);
  }
  /**
   * Modificar un módulo del catálogo.
   *
   * Modifica nombre, descripción y estado activo enviando la versión leída previamente; el código es inmutable. Requiere rol ADMIN sobre el módulo 'modules'. Los módulos del sistema no se pueden desactivar.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `update$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  update(params: Update$Params, context?: HttpContext): Observable<ModuleResponse> {
    return this.update$Response(params, context).pipe(
      map((r: StrictHttpResponse<ModuleResponse>): ModuleResponse => r.body)
    );
  }

  /** Path part for operation `list4()` */
  static readonly List4Path = '/api/v1/modules';

  /**
   * Listar módulos del catálogo.
   *
   * Devuelve todos los módulos, incluidos los inactivos, ordenados por código. Requiere rol READER o ADMIN sobre el módulo 'modules'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `list4()` instead.
   *
   * This method doesn't expect any request body.
   */
  list4$Response(params?: List4$Params, context?: HttpContext): Observable<StrictHttpResponse<Array<ModuleResponse>>> {
    return list4(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar módulos del catálogo.
   *
   * Devuelve todos los módulos, incluidos los inactivos, ordenados por código. Requiere rol READER o ADMIN sobre el módulo 'modules'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `list4$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  list4(params?: List4$Params, context?: HttpContext): Observable<Array<ModuleResponse>> {
    return this.list4$Response(params, context).pipe(
      map((r: StrictHttpResponse<Array<ModuleResponse>>): Array<ModuleResponse> => r.body)
    );
  }

}
