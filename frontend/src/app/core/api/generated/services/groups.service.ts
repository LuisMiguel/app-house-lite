/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';

import { BaseService } from '../base-service';
import { ApiConfiguration } from '../api-configuration';
import { StrictHttpResponse } from '../strict-http-response';

import { create2 } from '../fn/groups/create-2';
import { Create2$Params } from '../fn/groups/create-2';
import { delete2 } from '../fn/groups/delete-2';
import { Delete2$Params } from '../fn/groups/delete-2';
import { get3 } from '../fn/groups/get-3';
import { Get3$Params } from '../fn/groups/get-3';
import { GroupResponse } from '../models/group-response';
import { GroupTreeNodeResponse } from '../models/group-tree-node-response';
import { GroupUserPageResponse } from '../models/group-user-page-response';
import { list2 } from '../fn/groups/list-2';
import { List2$Params } from '../fn/groups/list-2';
import { move } from '../fn/groups/move';
import { Move$Params } from '../fn/groups/move';
import { tree } from '../fn/groups/tree';
import { Tree$Params } from '../fn/groups/tree';
import { update3 } from '../fn/groups/update-3';
import { Update3$Params } from '../fn/groups/update-3';
import { users } from '../fn/groups/users';
import { Users$Params } from '../fn/groups/users';

@Injectable({ providedIn: 'root' })
export class GroupsService extends BaseService {
  constructor(config: ApiConfiguration, http: HttpClient) {
    super(config, http);
  }

  /** Path part for operation `get3()` */
  static readonly Get3Path = '/api/v1/groups/{id}';

  /**
   * Consultar un grupo.
   *
   * Devuelve el grupo indicado si pertenece al subárbol visible del actor; si no existe o queda fuera, responde 404. Requiere rol READER o ADMIN sobre el módulo 'groups'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `get3()` instead.
   *
   * This method doesn't expect any request body.
   */
  get3$Response(params: Get3$Params, context?: HttpContext): Observable<StrictHttpResponse<GroupResponse>> {
    return get3(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar un grupo.
   *
   * Devuelve el grupo indicado si pertenece al subárbol visible del actor; si no existe o queda fuera, responde 404. Requiere rol READER o ADMIN sobre el módulo 'groups'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `get3$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  get3(params: Get3$Params, context?: HttpContext): Observable<GroupResponse> {
    return this.get3$Response(params, context).pipe(
      map((r: StrictHttpResponse<GroupResponse>): GroupResponse => r.body)
    );
  }

  /** Path part for operation `update3()` */
  static readonly Update3Path = '/api/v1/groups/{id}';

  /**
   * Modificar un grupo.
   *
   * Modifica nombre y descripción enviando la versión leída previamente. El nombre debe ser único entre hermanos excluyendo al propio grupo; la versión obsoleta responde 409 OPTIMISTIC_LOCK_CONFLICT. Requiere rol ADMIN sobre el módulo 'groups'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `update3()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  update3$Response(params: Update3$Params, context?: HttpContext): Observable<StrictHttpResponse<GroupResponse>> {
    return update3(this.http, this.rootUrl, params, context);
  }
  /**
   * Modificar un grupo.
   *
   * Modifica nombre y descripción enviando la versión leída previamente. El nombre debe ser único entre hermanos excluyendo al propio grupo; la versión obsoleta responde 409 OPTIMISTIC_LOCK_CONFLICT. Requiere rol ADMIN sobre el módulo 'groups'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `update3$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  update3(params: Update3$Params, context?: HttpContext): Observable<GroupResponse> {
    return this.update3$Response(params, context).pipe(
      map((r: StrictHttpResponse<GroupResponse>): GroupResponse => r.body)
    );
  }

  /** Path part for operation `delete2()` */
  static readonly Delete2Path = '/api/v1/groups/{id}';

  /**
   * Eliminar un grupo.
   *
   * Elimina un grupo vacío del subárbol visible. Se rechaza el grupo raíz, los grupos con hijos y los grupos con usuarios asignados. Requiere rol ADMIN sobre el módulo 'groups'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `delete2()` instead.
   *
   * This method doesn't expect any request body.
   */
  delete2$Response(params: Delete2$Params, context?: HttpContext): Observable<StrictHttpResponse<void>> {
    return delete2(this.http, this.rootUrl, params, context);
  }
  /**
   * Eliminar un grupo.
   *
   * Elimina un grupo vacío del subárbol visible. Se rechaza el grupo raíz, los grupos con hijos y los grupos con usuarios asignados. Requiere rol ADMIN sobre el módulo 'groups'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `delete2$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  delete2(params: Delete2$Params, context?: HttpContext): Observable<void> {
    return this.delete2$Response(params, context).pipe(
      map((r: StrictHttpResponse<void>): void => r.body)
    );
  }

  /** Path part for operation `move()` */
  static readonly MovePath = '/api/v1/groups/{id}/parent';

  /**
   * Mover un grupo a otro padre.
   *
   * Cambia el padre de un grupo dentro del subárbol visible. Exige la versión leída previamente. Rechaza el grupo raíz, los ciclos, los destinos fuera del subárbol (409 GROUP_MOVE_OUT_OF_SCOPE) y los nombres duplicados en el destino. Requiere rol ADMIN sobre el módulo 'groups'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `move()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  move$Response(params: Move$Params, context?: HttpContext): Observable<StrictHttpResponse<GroupResponse>> {
    return move(this.http, this.rootUrl, params, context);
  }
  /**
   * Mover un grupo a otro padre.
   *
   * Cambia el padre de un grupo dentro del subárbol visible. Exige la versión leída previamente. Rechaza el grupo raíz, los ciclos, los destinos fuera del subárbol (409 GROUP_MOVE_OUT_OF_SCOPE) y los nombres duplicados en el destino. Requiere rol ADMIN sobre el módulo 'groups'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `move$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  move(params: Move$Params, context?: HttpContext): Observable<GroupResponse> {
    return this.move$Response(params, context).pipe(
      map((r: StrictHttpResponse<GroupResponse>): GroupResponse => r.body)
    );
  }

  /** Path part for operation `list2()` */
  static readonly List2Path = '/api/v1/groups';

  /**
   * Listar grupos visibles.
   *
   * Devuelve el subárbol visible del actor en lista plana ordenada por id. Requiere rol READER o ADMIN sobre el módulo 'groups'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `list2()` instead.
   *
   * This method doesn't expect any request body.
   */
  list2$Response(params?: List2$Params, context?: HttpContext): Observable<StrictHttpResponse<Array<GroupResponse>>> {
    return list2(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar grupos visibles.
   *
   * Devuelve el subárbol visible del actor en lista plana ordenada por id. Requiere rol READER o ADMIN sobre el módulo 'groups'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `list2$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  list2(params?: List2$Params, context?: HttpContext): Observable<Array<GroupResponse>> {
    return this.list2$Response(params, context).pipe(
      map((r: StrictHttpResponse<Array<GroupResponse>>): Array<GroupResponse> => r.body)
    );
  }

  /** Path part for operation `create2()` */
  static readonly Create2Path = '/api/v1/groups';

  /**
   * Crear un grupo.
   *
   * Crea un grupo bajo un padre existente del subárbol visible del actor. El nombre es obligatorio, único entre hermanos y de máximo 120 caracteres. Requiere rol ADMIN sobre el módulo 'groups'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `create2()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  create2$Response(params: Create2$Params, context?: HttpContext): Observable<StrictHttpResponse<GroupResponse>> {
    return create2(this.http, this.rootUrl, params, context);
  }
  /**
   * Crear un grupo.
   *
   * Crea un grupo bajo un padre existente del subárbol visible del actor. El nombre es obligatorio, único entre hermanos y de máximo 120 caracteres. Requiere rol ADMIN sobre el módulo 'groups'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `create2$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  create2(params: Create2$Params, context?: HttpContext): Observable<GroupResponse> {
    return this.create2$Response(params, context).pipe(
      map((r: StrictHttpResponse<GroupResponse>): GroupResponse => r.body)
    );
  }

  /** Path part for operation `users()` */
  static readonly UsersPath = '/api/v1/groups/{id}/users';

  /**
   * Listar usuarios de un grupo.
   *
   * Devuelve los usuarios del grupo exacto paginados por id ascendente (page >= 0, 1 <= size <= 100; por defecto page=0 y size=20). Requiere rol READER o ADMIN sobre el módulo 'groups'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `users()` instead.
   *
   * This method doesn't expect any request body.
   */
  users$Response(params: Users$Params, context?: HttpContext): Observable<StrictHttpResponse<GroupUserPageResponse>> {
    return users(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar usuarios de un grupo.
   *
   * Devuelve los usuarios del grupo exacto paginados por id ascendente (page >= 0, 1 <= size <= 100; por defecto page=0 y size=20). Requiere rol READER o ADMIN sobre el módulo 'groups'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `users$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  users(params: Users$Params, context?: HttpContext): Observable<GroupUserPageResponse> {
    return this.users$Response(params, context).pipe(
      map((r: StrictHttpResponse<GroupUserPageResponse>): GroupUserPageResponse => r.body)
    );
  }

  /** Path part for operation `tree()` */
  static readonly TreePath = '/api/v1/groups/tree';

  /**
   * Consultar el árbol visible de grupos.
   *
   * Devuelve el subárbol visible del actor como árbol anidado con children. Requiere rol READER o ADMIN sobre el módulo 'groups' o, si no lo tiene, sobre el módulo 'users'; en ambos casos con la misma política de subárbol y solo para lectura (la escritura de grupos sigue exigiendo ADMIN en 'groups').
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `tree()` instead.
   *
   * This method doesn't expect any request body.
   */
  tree$Response(params?: Tree$Params, context?: HttpContext): Observable<StrictHttpResponse<Array<GroupTreeNodeResponse>>> {
    return tree(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar el árbol visible de grupos.
   *
   * Devuelve el subárbol visible del actor como árbol anidado con children. Requiere rol READER o ADMIN sobre el módulo 'groups' o, si no lo tiene, sobre el módulo 'users'; en ambos casos con la misma política de subárbol y solo para lectura (la escritura de grupos sigue exigiendo ADMIN en 'groups').
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `tree$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  tree(params?: Tree$Params, context?: HttpContext): Observable<Array<GroupTreeNodeResponse>> {
    return this.tree$Response(params, context).pipe(
      map((r: StrictHttpResponse<Array<GroupTreeNodeResponse>>): Array<GroupTreeNodeResponse> => r.body)
    );
  }

}
