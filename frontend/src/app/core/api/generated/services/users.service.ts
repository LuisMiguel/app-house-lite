/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';

import { BaseService } from '../base-service';
import { ApiConfiguration } from '../api-configuration';
import { StrictHttpResponse } from '../strict-http-response';

import { approve } from '../fn/users/approve';
import { Approve$Params } from '../fn/users/approve';
import { changeGroup } from '../fn/users/change-group';
import { ChangeGroup$Params } from '../fn/users/change-group';
import { changeModuleRole } from '../fn/users/change-module-role';
import { ChangeModuleRole$Params } from '../fn/users/change-module-role';
import { disable } from '../fn/users/disable';
import { Disable$Params } from '../fn/users/disable';
import { enable } from '../fn/users/enable';
import { Enable$Params } from '../fn/users/enable';
import { get4 } from '../fn/users/get-4';
import { Get4$Params } from '../fn/users/get-4';
import { list3 } from '../fn/users/list-3';
import { List3$Params } from '../fn/users/list-3';
import { MeModuleResponse } from '../models/me-module-response';
import { modules } from '../fn/users/modules';
import { Modules$Params } from '../fn/users/modules';
import { pendingCount } from '../fn/users/pending-count';
import { PendingCount$Params } from '../fn/users/pending-count';
import { PendingCountResponse } from '../models/pending-count-response';
import { reject } from '../fn/users/reject';
import { Reject$Params } from '../fn/users/reject';
import { reopen } from '../fn/users/reopen';
import { Reopen$Params } from '../fn/users/reopen';
import { update4 } from '../fn/users/update-4';
import { Update4$Params } from '../fn/users/update-4';
import { UserDetailResponse } from '../models/user-detail-response';
import { UserPageResponse } from '../models/user-page-response';

@Injectable({ providedIn: 'root' })
export class UsersService extends BaseService {
  constructor(config: ApiConfiguration, http: HttpClient) {
    super(config, http);
  }

  /** Path part for operation `changeModuleRole()` */
  static readonly ChangeModuleRolePath = '/api/v1/users/{id}/modules/{moduleCode}/role';

  /**
   * Cambiar el rol de un usuario en un módulo.
   *
   * Actualiza el rol del usuario sobre un módulo activo. Requiere rol ADMIN sobre el módulo 'users'; no se puede superar el rol propio ni reducir el propio rol en 'users' ni dejar el módulo sin administradores.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `changeModuleRole()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  changeModuleRole$Response(params: ChangeModuleRole$Params, context?: HttpContext): Observable<StrictHttpResponse<UserDetailResponse>> {
    return changeModuleRole(this.http, this.rootUrl, params, context);
  }
  /**
   * Cambiar el rol de un usuario en un módulo.
   *
   * Actualiza el rol del usuario sobre un módulo activo. Requiere rol ADMIN sobre el módulo 'users'; no se puede superar el rol propio ni reducir el propio rol en 'users' ni dejar el módulo sin administradores.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `changeModuleRole$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  changeModuleRole(params: ChangeModuleRole$Params, context?: HttpContext): Observable<UserDetailResponse> {
    return this.changeModuleRole$Response(params, context).pipe(
      map((r: StrictHttpResponse<UserDetailResponse>): UserDetailResponse => r.body)
    );
  }

  /** Path part for operation `changeGroup()` */
  static readonly ChangeGroupPath = '/api/v1/users/{id}/group';

  /**
   * Cambiar el grupo de un usuario.
   *
   * Asigna un grupo visible al usuario en estado APPROVED o DISABLED con la versión leída previamente. Requiere rol ADMIN sobre el módulo 'users'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `changeGroup()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  changeGroup$Response(params: ChangeGroup$Params, context?: HttpContext): Observable<StrictHttpResponse<UserDetailResponse>> {
    return changeGroup(this.http, this.rootUrl, params, context);
  }
  /**
   * Cambiar el grupo de un usuario.
   *
   * Asigna un grupo visible al usuario en estado APPROVED o DISABLED con la versión leída previamente. Requiere rol ADMIN sobre el módulo 'users'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `changeGroup$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  changeGroup(params: ChangeGroup$Params, context?: HttpContext): Observable<UserDetailResponse> {
    return this.changeGroup$Response(params, context).pipe(
      map((r: StrictHttpResponse<UserDetailResponse>): UserDetailResponse => r.body)
    );
  }

  /** Path part for operation `reopen()` */
  static readonly ReopenPath = '/api/v1/users/{id}/reopen';

  /**
   * Reabrir un usuario rechazado.
   *
   * Pasa un usuario REJECTED a PENDING sin grupo ni roles y avisa a los administradores del grupo raíz. Requiere rol ADMIN sobre el módulo 'users'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `reopen()` instead.
   *
   * This method doesn't expect any request body.
   */
  reopen$Response(params: Reopen$Params, context?: HttpContext): Observable<StrictHttpResponse<UserDetailResponse>> {
    return reopen(this.http, this.rootUrl, params, context);
  }
  /**
   * Reabrir un usuario rechazado.
   *
   * Pasa un usuario REJECTED a PENDING sin grupo ni roles y avisa a los administradores del grupo raíz. Requiere rol ADMIN sobre el módulo 'users'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `reopen$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  reopen(params: Reopen$Params, context?: HttpContext): Observable<UserDetailResponse> {
    return this.reopen$Response(params, context).pipe(
      map((r: StrictHttpResponse<UserDetailResponse>): UserDetailResponse => r.body)
    );
  }

  /** Path part for operation `reject()` */
  static readonly RejectPath = '/api/v1/users/{id}/reject';

  /**
   * Rechazar un usuario pendiente.
   *
   * Pasa un usuario PENDING a REJECTED, limpia grupo y roles. Requiere rol ADMIN sobre el módulo 'users'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `reject()` instead.
   *
   * This method doesn't expect any request body.
   */
  reject$Response(params: Reject$Params, context?: HttpContext): Observable<StrictHttpResponse<UserDetailResponse>> {
    return reject(this.http, this.rootUrl, params, context);
  }
  /**
   * Rechazar un usuario pendiente.
   *
   * Pasa un usuario PENDING a REJECTED, limpia grupo y roles. Requiere rol ADMIN sobre el módulo 'users'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `reject$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  reject(params: Reject$Params, context?: HttpContext): Observable<UserDetailResponse> {
    return this.reject$Response(params, context).pipe(
      map((r: StrictHttpResponse<UserDetailResponse>): UserDetailResponse => r.body)
    );
  }

  /** Path part for operation `enable()` */
  static readonly EnablePath = '/api/v1/users/{id}/enable';

  /**
   * Rehabilitar un usuario deshabilitado.
   *
   * Pasa un usuario DISABLED a APPROVED conservando grupo, roles y fecha de aprobación. Requiere rol ADMIN sobre el módulo 'users'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `enable()` instead.
   *
   * This method doesn't expect any request body.
   */
  enable$Response(params: Enable$Params, context?: HttpContext): Observable<StrictHttpResponse<UserDetailResponse>> {
    return enable(this.http, this.rootUrl, params, context);
  }
  /**
   * Rehabilitar un usuario deshabilitado.
   *
   * Pasa un usuario DISABLED a APPROVED conservando grupo, roles y fecha de aprobación. Requiere rol ADMIN sobre el módulo 'users'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `enable$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  enable(params: Enable$Params, context?: HttpContext): Observable<UserDetailResponse> {
    return this.enable$Response(params, context).pipe(
      map((r: StrictHttpResponse<UserDetailResponse>): UserDetailResponse => r.body)
    );
  }

  /** Path part for operation `disable()` */
  static readonly DisablePath = '/api/v1/users/{id}/disable';

  /**
   * Deshabilitar un usuario aprobado.
   *
   * Pasa un usuario APPROVED a DISABLED conservando grupo, roles y fecha de aprobación. Un administrador no puede deshabilitarse ni dejar el módulo 'users' sin administradores aprobados.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `disable()` instead.
   *
   * This method doesn't expect any request body.
   */
  disable$Response(params: Disable$Params, context?: HttpContext): Observable<StrictHttpResponse<UserDetailResponse>> {
    return disable(this.http, this.rootUrl, params, context);
  }
  /**
   * Deshabilitar un usuario aprobado.
   *
   * Pasa un usuario APPROVED a DISABLED conservando grupo, roles y fecha de aprobación. Un administrador no puede deshabilitarse ni dejar el módulo 'users' sin administradores aprobados.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `disable$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  disable(params: Disable$Params, context?: HttpContext): Observable<UserDetailResponse> {
    return this.disable$Response(params, context).pipe(
      map((r: StrictHttpResponse<UserDetailResponse>): UserDetailResponse => r.body)
    );
  }

  /** Path part for operation `approve()` */
  static readonly ApprovePath = '/api/v1/users/{id}/approve';

  /**
   * Aprobar un usuario pendiente.
   *
   * Pasa un usuario PENDING a APPROVED con grupo visible y roles opcionales por módulo (los no indicados quedan en NO_ACCESS). Requiere rol ADMIN sobre el módulo 'users' y alcance sobre el grupo raíz.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `approve()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  approve$Response(params: Approve$Params, context?: HttpContext): Observable<StrictHttpResponse<UserDetailResponse>> {
    return approve(this.http, this.rootUrl, params, context);
  }
  /**
   * Aprobar un usuario pendiente.
   *
   * Pasa un usuario PENDING a APPROVED con grupo visible y roles opcionales por módulo (los no indicados quedan en NO_ACCESS). Requiere rol ADMIN sobre el módulo 'users' y alcance sobre el grupo raíz.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `approve$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  approve(params: Approve$Params, context?: HttpContext): Observable<UserDetailResponse> {
    return this.approve$Response(params, context).pipe(
      map((r: StrictHttpResponse<UserDetailResponse>): UserDetailResponse => r.body)
    );
  }

  /** Path part for operation `get4()` */
  static readonly Get4Path = '/api/v1/users/{id}';

  /**
   * Consultar un usuario.
   *
   * Devuelve los datos del usuario, su versión, lastAccessAt (null si nunca ha accedido) y los módulos activos con su rol efectivo (NO_ACCESS si no hay fila o el usuario está PENDING/REJECTED). Requiere rol READER o ADMIN sobre el módulo 'users'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `get4()` instead.
   *
   * This method doesn't expect any request body.
   */
  get4$Response(params: Get4$Params, context?: HttpContext): Observable<StrictHttpResponse<UserDetailResponse>> {
    return get4(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar un usuario.
   *
   * Devuelve los datos del usuario, su versión, lastAccessAt (null si nunca ha accedido) y los módulos activos con su rol efectivo (NO_ACCESS si no hay fila o el usuario está PENDING/REJECTED). Requiere rol READER o ADMIN sobre el módulo 'users'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `get4$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  get4(params: Get4$Params, context?: HttpContext): Observable<UserDetailResponse> {
    return this.get4$Response(params, context).pipe(
      map((r: StrictHttpResponse<UserDetailResponse>): UserDetailResponse => r.body)
    );
  }

  /** Path part for operation `update4()` */
  static readonly Update4Path = '/api/v1/users/{id}';

  /**
   * Modificar nombre y apellidos de un usuario.
   *
   * Modifica firstName y/o lastName enviando la versión leída previamente. Requiere rol ADMIN sobre el módulo 'users'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `update4()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  update4$Response(params: Update4$Params, context?: HttpContext): Observable<StrictHttpResponse<UserDetailResponse>> {
    return update4(this.http, this.rootUrl, params, context);
  }
  /**
   * Modificar nombre y apellidos de un usuario.
   *
   * Modifica firstName y/o lastName enviando la versión leída previamente. Requiere rol ADMIN sobre el módulo 'users'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `update4$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  update4(params: Update4$Params, context?: HttpContext): Observable<UserDetailResponse> {
    return this.update4$Response(params, context).pipe(
      map((r: StrictHttpResponse<UserDetailResponse>): UserDetailResponse => r.body)
    );
  }

  /** Path part for operation `list3()` */
  static readonly List3Path = '/api/v1/users';

  /**
   * Listar usuarios visibles.
   *
   * Devuelve una página de usuarios visibles por el subárbol del actor, ordenada con los usuarios PENDING primero y por id ascendente en el resto, con filtros opcionales por estado y grupo. Incluye lastAccessAt (null si nunca ha accedido). Requiere rol READER o ADMIN sobre el módulo 'users'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `list3()` instead.
   *
   * This method doesn't expect any request body.
   */
  list3$Response(params?: List3$Params, context?: HttpContext): Observable<StrictHttpResponse<UserPageResponse>> {
    return list3(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar usuarios visibles.
   *
   * Devuelve una página de usuarios visibles por el subárbol del actor, ordenada con los usuarios PENDING primero y por id ascendente en el resto, con filtros opcionales por estado y grupo. Incluye lastAccessAt (null si nunca ha accedido). Requiere rol READER o ADMIN sobre el módulo 'users'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `list3$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  list3(params?: List3$Params, context?: HttpContext): Observable<UserPageResponse> {
    return this.list3$Response(params, context).pipe(
      map((r: StrictHttpResponse<UserPageResponse>): UserPageResponse => r.body)
    );
  }

  /** Path part for operation `pendingCount()` */
  static readonly PendingCountPath = '/api/v1/users/pending-count';

  /**
   * Contar usuarios pendientes visibles.
   *
   * Devuelve el número de usuarios PENDING visibles para el actor. Requiere rol READER o ADMIN sobre el módulo 'users'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `pendingCount()` instead.
   *
   * This method doesn't expect any request body.
   */
  pendingCount$Response(params?: PendingCount$Params, context?: HttpContext): Observable<StrictHttpResponse<PendingCountResponse>> {
    return pendingCount(this.http, this.rootUrl, params, context);
  }
  /**
   * Contar usuarios pendientes visibles.
   *
   * Devuelve el número de usuarios PENDING visibles para el actor. Requiere rol READER o ADMIN sobre el módulo 'users'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `pendingCount$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  pendingCount(params?: PendingCount$Params, context?: HttpContext): Observable<PendingCountResponse> {
    return this.pendingCount$Response(params, context).pipe(
      map((r: StrictHttpResponse<PendingCountResponse>): PendingCountResponse => r.body)
    );
  }

  /** Path part for operation `modules()` */
  static readonly ModulesPath = '/api/v1/me/modules';

  /**
   * Módulos visibles del usuario.
   *
   * Devuelve solo los módulos activos sobre los que el usuario tiene rol READER o ADMIN, junto con su rol. Los módulos inactivos quedan ocultos. Requiere sesión de un usuario APPROVED.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `modules()` instead.
   *
   * This method doesn't expect any request body.
   */
  modules$Response(params?: Modules$Params, context?: HttpContext): Observable<StrictHttpResponse<Array<MeModuleResponse>>> {
    return modules(this.http, this.rootUrl, params, context);
  }
  /**
   * Módulos visibles del usuario.
   *
   * Devuelve solo los módulos activos sobre los que el usuario tiene rol READER o ADMIN, junto con su rol. Los módulos inactivos quedan ocultos. Requiere sesión de un usuario APPROVED.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `modules$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  modules(params?: Modules$Params, context?: HttpContext): Observable<Array<MeModuleResponse>> {
    return this.modules$Response(params, context).pipe(
      map((r: StrictHttpResponse<Array<MeModuleResponse>>): Array<MeModuleResponse> => r.body)
    );
  }

}
