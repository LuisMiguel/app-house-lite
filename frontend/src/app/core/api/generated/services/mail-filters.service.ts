/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';

import { BaseService } from '../base-service';
import { ApiConfiguration } from '../api-configuration';
import { StrictHttpResponse } from '../strict-http-response';

import { accounts } from '../fn/mail-filters/accounts';
import { Accounts$Params } from '../fn/mail-filters/accounts';
import { activate } from '../fn/mail-filters/activate';
import { Activate$Params } from '../fn/mail-filters/activate';
import { create1 } from '../fn/mail-filters/create-1';
import { Create1$Params } from '../fn/mail-filters/create-1';
import { deactivate } from '../fn/mail-filters/deactivate';
import { Deactivate$Params } from '../fn/mail-filters/deactivate';
import { delete1 } from '../fn/mail-filters/delete-1';
import { Delete1$Params } from '../fn/mail-filters/delete-1';
import { get2 } from '../fn/mail-filters/get-2';
import { Get2$Params } from '../fn/mail-filters/get-2';
import { list1 } from '../fn/mail-filters/list-1';
import { List1$Params } from '../fn/mail-filters/list-1';
import { listExecutions } from '../fn/mail-filters/list-executions';
import { ListExecutions$Params } from '../fn/mail-filters/list-executions';
import { listRuns } from '../fn/mail-filters/list-runs';
import { ListRuns$Params } from '../fn/mail-filters/list-runs';
import { MailFilterAccountOptionResponse } from '../models/mail-filter-account-option-response';
import { MailFilterExecutionPageResponse } from '../models/mail-filter-execution-page-response';
import { MailFilterLimitsResponse } from '../models/mail-filter-limits-response';
import { MailFilterMatchPageResponse } from '../models/mail-filter-match-page-response';
import { MailFilterPageResponse } from '../models/mail-filter-page-response';
import { MailFilterResponse } from '../models/mail-filter-response';
import { MailFilterRunPageResponse } from '../models/mail-filter-run-page-response';
import { MailFilterRunResponse } from '../models/mail-filter-run-response';
import { MailFilterSummaryResponse } from '../models/mail-filter-summary-response';
import { matches } from '../fn/mail-filters/matches';
import { Matches$Params } from '../fn/mail-filters/matches';
import { ProcessorResponse } from '../models/processor-response';
import { processors } from '../fn/mail-filters/processors';
import { Processors$Params } from '../fn/mail-filters/processors';
import { reprocess } from '../fn/mail-filters/reprocess';
import { Reprocess$Params } from '../fn/mail-filters/reprocess';
import { reprocessMessage } from '../fn/mail-filters/reprocess-message';
import { ReprocessMessage$Params } from '../fn/mail-filters/reprocess-message';
import { run } from '../fn/mail-filters/run';
import { Run$Params } from '../fn/mail-filters/run';
import { settings } from '../fn/mail-filters/settings';
import { Settings$Params } from '../fn/mail-filters/settings';
import { summary } from '../fn/mail-filters/summary';
import { Summary$Params } from '../fn/mail-filters/summary';
import { update2 } from '../fn/mail-filters/update-2';
import { Update2$Params } from '../fn/mail-filters/update-2';

@Injectable({ providedIn: 'root' })
export class MailFiltersService extends BaseService {
  constructor(config: ApiConfiguration, http: HttpClient) {
    super(config, http);
  }

  /** Path part for operation `get2()` */
  static readonly Get2Path = '/api/v1/mail-filters/{id}';

  /**
   * Consultar un filtro de correo.
   *
   * Devuelve el filtro no eliminado si su cuenta pertenece al subárbol visible del actor; si no existe o queda fuera responde 404. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `get2()` instead.
   *
   * This method doesn't expect any request body.
   */
  get2$Response(params: Get2$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterResponse>> {
    return get2(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar un filtro de correo.
   *
   * Devuelve el filtro no eliminado si su cuenta pertenece al subárbol visible del actor; si no existe o queda fuera responde 404. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `get2$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  get2(params: Get2$Params, context?: HttpContext): Observable<MailFilterResponse> {
    return this.get2$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterResponse>): MailFilterResponse => r.body)
    );
  }

  /** Path part for operation `update2()` */
  static readonly Update2Path = '/api/v1/mail-filters/{id}';

  /**
   * Modificar un filtro de correo.
   *
   * Modifica nombre, descripción, cuenta, criterios, procesador y periodicidad con la versión leída previamente; no altera el estado activo ni el histórico de procesado. Valida alcance en la cuenta actual y, si cambia, en la nueva. La contraseña de procesado omitida o vacía conserva la actual, una cadena no vacía la sustituye y clearProcessorPassword=true la elimina; enviar ambas a la vez es 400 VALIDATION_ERROR. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `update2()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  update2$Response(params: Update2$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterResponse>> {
    return update2(this.http, this.rootUrl, params, context);
  }
  /**
   * Modificar un filtro de correo.
   *
   * Modifica nombre, descripción, cuenta, criterios, procesador y periodicidad con la versión leída previamente; no altera el estado activo ni el histórico de procesado. Valida alcance en la cuenta actual y, si cambia, en la nueva. La contraseña de procesado omitida o vacía conserva la actual, una cadena no vacía la sustituye y clearProcessorPassword=true la elimina; enviar ambas a la vez es 400 VALIDATION_ERROR. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `update2$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  update2(params: Update2$Params, context?: HttpContext): Observable<MailFilterResponse> {
    return this.update2$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterResponse>): MailFilterResponse => r.body)
    );
  }

  /** Path part for operation `delete1()` */
  static readonly Delete1Path = '/api/v1/mail-filters/{id}';

  /**
   * Eliminar un filtro de correo.
   *
   * Si el filtro no tiene histórico de procesado lo borra físicamente; si lo tiene lo marca como eliminado y desactivado conservando el histórico y liberando el nombre. Ambos casos responden 204 y auditan MAIL_FILTER_DELETED. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `delete1()` instead.
   *
   * This method doesn't expect any request body.
   */
  delete1$Response(params: Delete1$Params, context?: HttpContext): Observable<StrictHttpResponse<void>> {
    return delete1(this.http, this.rootUrl, params, context);
  }
  /**
   * Eliminar un filtro de correo.
   *
   * Si el filtro no tiene histórico de procesado lo borra físicamente; si lo tiene lo marca como eliminado y desactivado conservando el histórico y liberando el nombre. Ambos casos responden 204 y auditan MAIL_FILTER_DELETED. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `delete1$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  delete1(params: Delete1$Params, context?: HttpContext): Observable<void> {
    return this.delete1$Response(params, context).pipe(
      map((r: StrictHttpResponse<void>): void => r.body)
    );
  }

  /** Path part for operation `list1()` */
  static readonly List1Path = '/api/v1/mail-filters';

  /**
   * Listar filtros de correo visibles.
   *
   * Devuelve los filtros no eliminados de cuentas en el subárbol visible del actor paginados por id ascendente (page >= 0, 1 <= size <= 100; por defecto page=0 y size=20), con filtros opcionales por cuenta y estado activo. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `list1()` instead.
   *
   * This method doesn't expect any request body.
   */
  list1$Response(params?: List1$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterPageResponse>> {
    return list1(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar filtros de correo visibles.
   *
   * Devuelve los filtros no eliminados de cuentas en el subárbol visible del actor paginados por id ascendente (page >= 0, 1 <= size <= 100; por defecto page=0 y size=20), con filtros opcionales por cuenta y estado activo. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `list1$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  list1(params?: List1$Params, context?: HttpContext): Observable<MailFilterPageResponse> {
    return this.list1$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterPageResponse>): MailFilterPageResponse => r.body)
    );
  }

  /** Path part for operation `create1()` */
  static readonly Create1Path = '/api/v1/mail-filters';

  /**
   * Crear un filtro de correo.
   *
   * Crea un filtro siempre inactivo en la cuenta indicada dentro del subárbol visible del actor. Valida criterios, regex acotada, procesador del catálogo y periodicidad mínima; el nombre es único por cuenta entre filtros no eliminados. La contraseña de procesado es opcional, de solo escritura y se guarda cifrada; nunca se devuelve en la respuesta. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `create1()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  create1$Response(params: Create1$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterResponse>> {
    return create1(this.http, this.rootUrl, params, context);
  }
  /**
   * Crear un filtro de correo.
   *
   * Crea un filtro siempre inactivo en la cuenta indicada dentro del subárbol visible del actor. Valida criterios, regex acotada, procesador del catálogo y periodicidad mínima; el nombre es único por cuenta entre filtros no eliminados. La contraseña de procesado es opcional, de solo escritura y se guarda cifrada; nunca se devuelve en la respuesta. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `create1$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  create1(params: Create1$Params, context?: HttpContext): Observable<MailFilterResponse> {
    return this.create1$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterResponse>): MailFilterResponse => r.body)
    );
  }

  /** Path part for operation `run()` */
  static readonly RunPath = '/api/v1/mail-filters/{id}/run';

  /**
   * Lanzar una ejecución manual de un filtro de correo.
   *
   * Crea y encola un run MANUAL con el actor como responsable, también si el filtro está inactivo. Si ya hay una ejecución en curso para el filtro responde 409 FILTER_RUN_IN_PROGRESS. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `run()` instead.
   *
   * This method doesn't expect any request body.
   */
  run$Response(params: Run$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterRunResponse>> {
    return run(this.http, this.rootUrl, params, context);
  }
  /**
   * Lanzar una ejecución manual de un filtro de correo.
   *
   * Crea y encola un run MANUAL con el actor como responsable, también si el filtro está inactivo. Si ya hay una ejecución en curso para el filtro responde 409 FILTER_RUN_IN_PROGRESS. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `run$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  run(params: Run$Params, context?: HttpContext): Observable<MailFilterRunResponse> {
    return this.run$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterRunResponse>): MailFilterRunResponse => r.body)
    );
  }

  /** Path part for operation `reprocess()` */
  static readonly ReprocessPath = '/api/v1/mail-filters/{id}/reprocess';

  /**
   * Reprocesar correos de un filtro de correo.
   *
   * Reinicia y encola un run MANUAL para reintentar las parejas en ERROR o FAILED, o todas las parejas con all=true (incluidas PROCESSED y PENDING). Si ya hay una ejecución en curso responde 409 FILTER_RUN_IN_PROGRESS. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `reprocess()` instead.
   *
   * This method doesn't expect any request body.
   */
  reprocess$Response(params: Reprocess$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterRunResponse>> {
    return reprocess(this.http, this.rootUrl, params, context);
  }
  /**
   * Reprocesar correos de un filtro de correo.
   *
   * Reinicia y encola un run MANUAL para reintentar las parejas en ERROR o FAILED, o todas las parejas con all=true (incluidas PROCESSED y PENDING). Si ya hay una ejecución en curso responde 409 FILTER_RUN_IN_PROGRESS. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `reprocess$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  reprocess(params: Reprocess$Params, context?: HttpContext): Observable<MailFilterRunResponse> {
    return this.reprocess$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterRunResponse>): MailFilterRunResponse => r.body)
    );
  }

  /** Path part for operation `reprocessMessage()` */
  static readonly ReprocessMessagePath = '/api/v1/mail-filters/{id}/executions/{messageId}/reprocess';

  /**
   * Reprocesar un correo concreto de un filtro de correo.
   *
   * Reinicia y encola un run MANUAL que procesa solo la pareja indicada sin reevaluar criterios de coincidencia; si la pareja no existe responde 404. Si ya hay una ejecución en curso responde 409 FILTER_RUN_IN_PROGRESS. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `reprocessMessage()` instead.
   *
   * This method doesn't expect any request body.
   */
  reprocessMessage$Response(params: ReprocessMessage$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterRunResponse>> {
    return reprocessMessage(this.http, this.rootUrl, params, context);
  }
  /**
   * Reprocesar un correo concreto de un filtro de correo.
   *
   * Reinicia y encola un run MANUAL que procesa solo la pareja indicada sin reevaluar criterios de coincidencia; si la pareja no existe responde 404. Si ya hay una ejecución en curso responde 409 FILTER_RUN_IN_PROGRESS. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `reprocessMessage$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  reprocessMessage(params: ReprocessMessage$Params, context?: HttpContext): Observable<MailFilterRunResponse> {
    return this.reprocessMessage$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterRunResponse>): MailFilterRunResponse => r.body)
    );
  }

  /** Path part for operation `deactivate()` */
  static readonly DeactivatePath = '/api/v1/mail-filters/{id}/deactivate';

  /**
   * Desactivar un filtro de correo.
   *
   * Desactiva el filtro si estaba activo; si ya estaba inactivo devuelve el filtro sin cambios. No comprueba el estado de la cuenta. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `deactivate()` instead.
   *
   * This method doesn't expect any request body.
   */
  deactivate$Response(params: Deactivate$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterResponse>> {
    return deactivate(this.http, this.rootUrl, params, context);
  }
  /**
   * Desactivar un filtro de correo.
   *
   * Desactiva el filtro si estaba activo; si ya estaba inactivo devuelve el filtro sin cambios. No comprueba el estado de la cuenta. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `deactivate$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  deactivate(params: Deactivate$Params, context?: HttpContext): Observable<MailFilterResponse> {
    return this.deactivate$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterResponse>): MailFilterResponse => r.body)
    );
  }

  /** Path part for operation `activate()` */
  static readonly ActivatePath = '/api/v1/mail-filters/{id}/activate';

  /**
   * Activar un filtro de correo.
   *
   * Activa el filtro si su cuenta existe y no está DISABLED (si lo está responde 409 MAIL_FILTER_ACCOUNT_DISABLED). Si ya estaba activo devuelve el filtro sin cambios. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `activate()` instead.
   *
   * This method doesn't expect any request body.
   */
  activate$Response(params: Activate$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterResponse>> {
    return activate(this.http, this.rootUrl, params, context);
  }
  /**
   * Activar un filtro de correo.
   *
   * Activa el filtro si su cuenta existe y no está DISABLED (si lo está responde 409 MAIL_FILTER_ACCOUNT_DISABLED). Si ya estaba activo devuelve el filtro sin cambios. Requiere rol ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `activate$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  activate(params: Activate$Params, context?: HttpContext): Observable<MailFilterResponse> {
    return this.activate$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterResponse>): MailFilterResponse => r.body)
    );
  }

  /** Path part for operation `summary()` */
  static readonly SummaryPath = '/api/v1/mail-filters/{id}/summary';

  /**
   * Consultar el resumen de ejecución de un filtro.
   *
   * Devuelve la fecha de la última ejecución, si hay un run en curso y los contadores por estado de las parejas filtro-correo. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `summary()` instead.
   *
   * This method doesn't expect any request body.
   */
  summary$Response(params: Summary$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterSummaryResponse>> {
    return summary(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar el resumen de ejecución de un filtro.
   *
   * Devuelve la fecha de la última ejecución, si hay un run en curso y los contadores por estado de las parejas filtro-correo. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `summary$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  summary(params: Summary$Params, context?: HttpContext): Observable<MailFilterSummaryResponse> {
    return this.summary$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterSummaryResponse>): MailFilterSummaryResponse => r.body)
    );
  }

  /** Path part for operation `listRuns()` */
  static readonly ListRunsPath = '/api/v1/mail-filters/{id}/runs';

  /**
   * Listar el histórico de ejecuciones de un filtro.
   *
   * Devuelve los runs del filtro ordenados por fecha de inicio descendente (page >= 0, 1 <= size <= 100; por defecto 0/20). Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `listRuns()` instead.
   *
   * This method doesn't expect any request body.
   */
  listRuns$Response(params: ListRuns$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterRunPageResponse>> {
    return listRuns(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar el histórico de ejecuciones de un filtro.
   *
   * Devuelve los runs del filtro ordenados por fecha de inicio descendente (page >= 0, 1 <= size <= 100; por defecto 0/20). Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `listRuns$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  listRuns(params: ListRuns$Params, context?: HttpContext): Observable<MailFilterRunPageResponse> {
    return this.listRuns$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterRunPageResponse>): MailFilterRunPageResponse => r.body)
    );
  }

  /** Path part for operation `matches()` */
  static readonly MatchesPath = '/api/v1/mail-filters/{id}/matches';

  /**
   * Vista previa de correos que coinciden con un filtro.
   *
   * Devuelve los correos ya registrados de la cuenta que coinciden con los criterios actuales del filtro, también si el filtro está inactivo, paginados de forma exacta (page >= 0, 1 <= size <= 100; por defecto page=0 y size=20). Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `matches()` instead.
   *
   * This method doesn't expect any request body.
   */
  matches$Response(params: Matches$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterMatchPageResponse>> {
    return matches(this.http, this.rootUrl, params, context);
  }
  /**
   * Vista previa de correos que coinciden con un filtro.
   *
   * Devuelve los correos ya registrados de la cuenta que coinciden con los criterios actuales del filtro, también si el filtro está inactivo, paginados de forma exacta (page >= 0, 1 <= size <= 100; por defecto page=0 y size=20). Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `matches$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  matches(params: Matches$Params, context?: HttpContext): Observable<MailFilterMatchPageResponse> {
    return this.matches$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterMatchPageResponse>): MailFilterMatchPageResponse => r.body)
    );
  }

  /** Path part for operation `listExecutions()` */
  static readonly ListExecutionsPath = '/api/v1/mail-filters/{id}/executions';

  /**
   * Listar ejecuciones por correo de un filtro.
   *
   * Devuelve las parejas filtro-correo paginadas por fecha del correo descendente (page >= 0, 1 <= size <= 100; por defecto 0/20), con asunto, remitente y fecha del mensaje y filtro opcional status. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `listExecutions()` instead.
   *
   * This method doesn't expect any request body.
   */
  listExecutions$Response(params: ListExecutions$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterExecutionPageResponse>> {
    return listExecutions(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar ejecuciones por correo de un filtro.
   *
   * Devuelve las parejas filtro-correo paginadas por fecha del correo descendente (page >= 0, 1 <= size <= 100; por defecto 0/20), con asunto, remitente y fecha del mensaje y filtro opcional status. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `listExecutions$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  listExecutions(params: ListExecutions$Params, context?: HttpContext): Observable<MailFilterExecutionPageResponse> {
    return this.listExecutions$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterExecutionPageResponse>): MailFilterExecutionPageResponse => r.body)
    );
  }

  /** Path part for operation `settings()` */
  static readonly SettingsPath = '/api/v1/mail-filters/settings';

  /**
   * Consultar límites de configuración de filtros.
   *
   * Devuelve la periodicidad mínima en minutos y la longitud máxima de regex efectivas del módulo para validar en cliente. No expone timeout ni secretos. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `settings()` instead.
   *
   * This method doesn't expect any request body.
   */
  settings$Response(params?: Settings$Params, context?: HttpContext): Observable<StrictHttpResponse<MailFilterLimitsResponse>> {
    return settings(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar límites de configuración de filtros.
   *
   * Devuelve la periodicidad mínima en minutos y la longitud máxima de regex efectivas del módulo para validar en cliente. No expone timeout ni secretos. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `settings$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  settings(params?: Settings$Params, context?: HttpContext): Observable<MailFilterLimitsResponse> {
    return this.settings$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailFilterLimitsResponse>): MailFilterLimitsResponse => r.body)
    );
  }

  /** Path part for operation `processors()` */
  static readonly ProcessorsPath = '/api/v1/mail-filters/processors';

  /**
   * Listar procesadores de correo disponibles.
   *
   * Devuelve los códigos estables del catálogo de procesadores ordenados alfabéticamente. Es un catálogo global: no exige alcance de grupo. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `processors()` instead.
   *
   * This method doesn't expect any request body.
   */
  processors$Response(params?: Processors$Params, context?: HttpContext): Observable<StrictHttpResponse<Array<ProcessorResponse>>> {
    return processors(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar procesadores de correo disponibles.
   *
   * Devuelve los códigos estables del catálogo de procesadores ordenados alfabéticamente. Es un catálogo global: no exige alcance de grupo. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `processors$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  processors(params?: Processors$Params, context?: HttpContext): Observable<Array<ProcessorResponse>> {
    return this.processors$Response(params, context).pipe(
      map((r: StrictHttpResponse<Array<ProcessorResponse>>): Array<ProcessorResponse> => r.body)
    );
  }

  /** Path part for operation `accounts()` */
  static readonly AccountsPath = '/api/v1/mail-filters/accounts';

  /**
   * Listar cuentas visibles para filtros de correo.
   *
   * Devuelve la proyección de solo lectura de las cuentas cuyo grupo pertenece al subárbol visible del actor, ordenadas por id ascendente: id, name, groupId y groupName si el grupo se resuelve. Nunca expone email, token ni estado. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `accounts()` instead.
   *
   * This method doesn't expect any request body.
   */
  accounts$Response(params?: Accounts$Params, context?: HttpContext): Observable<StrictHttpResponse<Array<MailFilterAccountOptionResponse>>> {
    return accounts(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar cuentas visibles para filtros de correo.
   *
   * Devuelve la proyección de solo lectura de las cuentas cuyo grupo pertenece al subárbol visible del actor, ordenadas por id ascendente: id, name, groupId y groupName si el grupo se resuelve. Nunca expone email, token ni estado. Requiere rol READER o ADMIN sobre el módulo 'mail-filters'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `accounts$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  accounts(params?: Accounts$Params, context?: HttpContext): Observable<Array<MailFilterAccountOptionResponse>> {
    return this.accounts$Response(params, context).pipe(
      map((r: StrictHttpResponse<Array<MailFilterAccountOptionResponse>>): Array<MailFilterAccountOptionResponse> => r.body)
    );
  }

}
