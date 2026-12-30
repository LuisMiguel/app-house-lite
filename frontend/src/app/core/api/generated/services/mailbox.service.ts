/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';

import { BaseService } from '../base-service';
import { ApiConfiguration } from '../api-configuration';
import { StrictHttpResponse } from '../strict-http-response';

import { AuthorizationUrlResponse } from '../models/authorization-url-response';
import { authorize } from '../fn/mailbox/authorize';
import { Authorize$Params } from '../fn/mailbox/authorize';
import { create } from '../fn/mailbox/create';
import { Create$Params } from '../fn/mailbox/create';
import { deleteOperation } from '../fn/mailbox/delete';
import { Delete$Params } from '../fn/mailbox/delete';
import { downloadAttachment } from '../fn/mailbox/download-attachment';
import { DownloadAttachment$Params } from '../fn/mailbox/download-attachment';
import { get1 } from '../fn/mailbox/get-1';
import { Get1$Params } from '../fn/mailbox/get-1';
import { getMessage } from '../fn/mailbox/get-message';
import { GetMessage$Params } from '../fn/mailbox/get-message';
import { getSyncState } from '../fn/mailbox/get-sync-state';
import { GetSyncState$Params } from '../fn/mailbox/get-sync-state';
import { list } from '../fn/mailbox/list';
import { List$Params } from '../fn/mailbox/list';
import { listMessages } from '../fn/mailbox/list-messages';
import { ListMessages$Params } from '../fn/mailbox/list-messages';
import { MailAccountPageResponse } from '../models/mail-account-page-response';
import { MailAccountResponse } from '../models/mail-account-response';
import { MailMessageDetailResponse } from '../models/mail-message-detail-response';
import { MailMessagePageResponse } from '../models/mail-message-page-response';
import { MailSyncStateResponse } from '../models/mail-sync-state-response';
import { triggerSync } from '../fn/mailbox/trigger-sync';
import { TriggerSync$Params } from '../fn/mailbox/trigger-sync';
import { update1 } from '../fn/mailbox/update-1';
import { Update1$Params } from '../fn/mailbox/update-1';

@Injectable({ providedIn: 'root' })
export class MailboxService extends BaseService {
  constructor(config: ApiConfiguration, http: HttpClient) {
    super(config, http);
  }

  /** Path part for operation `get1()` */
  static readonly Get1Path = '/api/v1/mailbox/accounts/{id}';

  /**
   * Consultar una cuenta de correo.
   *
   * Devuelve la cuenta si pertenece al subárbol visible del actor; si no existe o queda fuera responde 404. Nunca expone el token. Requiere rol READER o ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `get1()` instead.
   *
   * This method doesn't expect any request body.
   */
  get1$Response(params: Get1$Params, context?: HttpContext): Observable<StrictHttpResponse<MailAccountResponse>> {
    return get1(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar una cuenta de correo.
   *
   * Devuelve la cuenta si pertenece al subárbol visible del actor; si no existe o queda fuera responde 404. Nunca expone el token. Requiere rol READER o ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `get1$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  get1(params: Get1$Params, context?: HttpContext): Observable<MailAccountResponse> {
    return this.get1$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailAccountResponse>): MailAccountResponse => r.body)
    );
  }

  /** Path part for operation `update1()` */
  static readonly Update1Path = '/api/v1/mailbox/accounts/{id}';

  /**
   * Modificar una cuenta de correo.
   *
   * Modifica el nombre, la descripción y, opcionalmente, el estado enviando la versión leída previamente. El email es inmutable: si se envía se ignora. Una descripción nula o vacía borra la descripción. Permite pasar a DISABLED desde cualquier estado y, desde DISABLED, solo a CONNECTED con token o PENDING_AUTH sin token. Requiere rol ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `update1()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  update1$Response(params: Update1$Params, context?: HttpContext): Observable<StrictHttpResponse<MailAccountResponse>> {
    return update1(this.http, this.rootUrl, params, context);
  }
  /**
   * Modificar una cuenta de correo.
   *
   * Modifica el nombre, la descripción y, opcionalmente, el estado enviando la versión leída previamente. El email es inmutable: si se envía se ignora. Una descripción nula o vacía borra la descripción. Permite pasar a DISABLED desde cualquier estado y, desde DISABLED, solo a CONNECTED con token o PENDING_AUTH sin token. Requiere rol ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `update1$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  update1(params: Update1$Params, context?: HttpContext): Observable<MailAccountResponse> {
    return this.update1$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailAccountResponse>): MailAccountResponse => r.body)
    );
  }

  /** Path part for operation `delete()` */
  static readonly DeletePath = '/api/v1/mailbox/accounts/{id}';

  /**
   * Eliminar una cuenta de correo.
   *
   * Elimina una cuenta vacía del subárbol visible y revoca su token en Google en modo best-effort. Si tiene correos sincronizados o filtros responde 409 MAIL_ACCOUNT_HAS_DATA. Requiere rol ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `delete()` instead.
   *
   * This method doesn't expect any request body.
   */
  delete$Response(params: Delete$Params, context?: HttpContext): Observable<StrictHttpResponse<void>> {
    return deleteOperation(this.http, this.rootUrl, params, context);
  }
  /**
   * Eliminar una cuenta de correo.
   *
   * Elimina una cuenta vacía del subárbol visible y revoca su token en Google en modo best-effort. Si tiene correos sincronizados o filtros responde 409 MAIL_ACCOUNT_HAS_DATA. Requiere rol ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `delete$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  delete(params: Delete$Params, context?: HttpContext): Observable<void> {
    return this.delete$Response(params, context).pipe(
      map((r: StrictHttpResponse<void>): void => r.body)
    );
  }

  /** Path part for operation `downloadAttachment()` */
  static readonly DownloadAttachmentPath = '/api/v1/mailbox/attachments/{id}/download';

  /**
   * Descargar un adjunto de correo.
   *
   * Devuelve el contenido binario de un adjunto, sirviéndolo del almacenamiento local si ya está descargado o recuperándolo de Gmail si la cuenta está CONNECTED. Responde 404 si el adjunto no existe o la cuenta propietaria está fuera del alcance visible, 409 si hay que recuperarlo y la cuenta no está CONNECTED y 504 si se supera el tiempo máximo de descarga. Requiere rol READER o ADMIN sobre el módulo 'mailbox' y CSRF por ser POST.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `downloadAttachment()` instead.
   *
   * This method doesn't expect any request body.
   */
  downloadAttachment$Response(params: DownloadAttachment$Params, context?: HttpContext): Observable<StrictHttpResponse<Blob>> {
    return downloadAttachment(this.http, this.rootUrl, params, context);
  }
  /**
   * Descargar un adjunto de correo.
   *
   * Devuelve el contenido binario de un adjunto, sirviéndolo del almacenamiento local si ya está descargado o recuperándolo de Gmail si la cuenta está CONNECTED. Responde 404 si el adjunto no existe o la cuenta propietaria está fuera del alcance visible, 409 si hay que recuperarlo y la cuenta no está CONNECTED y 504 si se supera el tiempo máximo de descarga. Requiere rol READER o ADMIN sobre el módulo 'mailbox' y CSRF por ser POST.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `downloadAttachment$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  downloadAttachment(params: DownloadAttachment$Params, context?: HttpContext): Observable<Blob> {
    return this.downloadAttachment$Response(params, context).pipe(
      map((r: StrictHttpResponse<Blob>): Blob => r.body)
    );
  }

  /** Path part for operation `list()` */
  static readonly ListPath = '/api/v1/mailbox/accounts';

  /**
   * Listar cuentas de correo visibles.
   *
   * Devuelve las cuentas de los grupos visibles del actor paginadas por id ascendente (page >= 0, 1 <= size <= 100; por defecto page=0 y size=20). Requiere rol READER o ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `list()` instead.
   *
   * This method doesn't expect any request body.
   */
  list$Response(params?: List$Params, context?: HttpContext): Observable<StrictHttpResponse<MailAccountPageResponse>> {
    return list(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar cuentas de correo visibles.
   *
   * Devuelve las cuentas de los grupos visibles del actor paginadas por id ascendente (page >= 0, 1 <= size <= 100; por defecto page=0 y size=20). Requiere rol READER o ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `list$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  list(params?: List$Params, context?: HttpContext): Observable<MailAccountPageResponse> {
    return this.list$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailAccountPageResponse>): MailAccountPageResponse => r.body)
    );
  }

  /** Path part for operation `create()` */
  static readonly CreatePath = '/api/v1/mailbox/accounts';

  /**
   * Crear una cuenta de correo.
   *
   * Crea una cuenta de Gmail en estado PENDING_AUTH para un grupo del subárbol visible del actor con nombre, email obligatorio (normalizado a minúsculas y único sin distinguir mayúsculas), descripción opcional y grupo. Requiere rol ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `create()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  create$Response(params: Create$Params, context?: HttpContext): Observable<StrictHttpResponse<MailAccountResponse>> {
    return create(this.http, this.rootUrl, params, context);
  }
  /**
   * Crear una cuenta de correo.
   *
   * Crea una cuenta de Gmail en estado PENDING_AUTH para un grupo del subárbol visible del actor con nombre, email obligatorio (normalizado a minúsculas y único sin distinguir mayúsculas), descripción opcional y grupo. Requiere rol ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `create$Response()` instead.
   *
   * This method sends `application/json` and handles request body of type `application/json`.
   */
  create(params: Create$Params, context?: HttpContext): Observable<MailAccountResponse> {
    return this.create$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailAccountResponse>): MailAccountResponse => r.body)
    );
  }

  /** Path part for operation `triggerSync()` */
  static readonly TriggerSyncPath = '/api/v1/mailbox/accounts/{id}/sync';

  /**
   * Lanzar una sincronización manual de la cuenta.
   *
   * Encola una sincronización asíncrona de metadatos y lista de adjuntos de la cuenta CONNECTED y responde 202 sin esperar el resultado. Si ya hay una en curso responde 409 SYNC_IN_PROGRESS; si la cuenta no está CONNECTED responde 409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION. Requiere rol ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `triggerSync()` instead.
   *
   * This method doesn't expect any request body.
   */
  triggerSync$Response(params: TriggerSync$Params, context?: HttpContext): Observable<StrictHttpResponse<void>> {
    return triggerSync(this.http, this.rootUrl, params, context);
  }
  /**
   * Lanzar una sincronización manual de la cuenta.
   *
   * Encola una sincronización asíncrona de metadatos y lista de adjuntos de la cuenta CONNECTED y responde 202 sin esperar el resultado. Si ya hay una en curso responde 409 SYNC_IN_PROGRESS; si la cuenta no está CONNECTED responde 409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION. Requiere rol ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `triggerSync$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  triggerSync(params: TriggerSync$Params, context?: HttpContext): Observable<void> {
    return this.triggerSync$Response(params, context).pipe(
      map((r: StrictHttpResponse<void>): void => r.body)
    );
  }

  /** Path part for operation `authorize()` */
  static readonly AuthorizePath = '/api/v1/mailbox/accounts/{id}/authorize';

  /**
   * Iniciar la autorización OAuth2 de Google.
   *
   * Genera un state de un solo uso en la sesión y devuelve la URL de consentimiento de Google con scope gmail.readonly, access_type=offline, prompt=select_account consent y login_hint con el email registrado de la cuenta. Una cuenta DISABLED responde 409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION. Requiere rol ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `authorize()` instead.
   *
   * This method doesn't expect any request body.
   */
  authorize$Response(params: Authorize$Params, context?: HttpContext): Observable<StrictHttpResponse<AuthorizationUrlResponse>> {
    return authorize(this.http, this.rootUrl, params, context);
  }
  /**
   * Iniciar la autorización OAuth2 de Google.
   *
   * Genera un state de un solo uso en la sesión y devuelve la URL de consentimiento de Google con scope gmail.readonly, access_type=offline, prompt=select_account consent y login_hint con el email registrado de la cuenta. Una cuenta DISABLED responde 409 MAIL_ACCOUNT_INVALID_STATE_TRANSITION. Requiere rol ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `authorize$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  authorize(params: Authorize$Params, context?: HttpContext): Observable<AuthorizationUrlResponse> {
    return this.authorize$Response(params, context).pipe(
      map((r: StrictHttpResponse<AuthorizationUrlResponse>): AuthorizationUrlResponse => r.body)
    );
  }

  /** Path part for operation `getMessage()` */
  static readonly GetMessagePath = '/api/v1/mailbox/messages/{id}';

  /**
   * Consultar el detalle de un correo sincronizado.
   *
   * Devuelve los metadatos del correo y sus adjuntos con estado y sin identificadores internos de Gmail ni rutas locales. Responde 404 si no existe o la cuenta propietaria está fuera del alcance visible. Requiere rol READER o ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `getMessage()` instead.
   *
   * This method doesn't expect any request body.
   */
  getMessage$Response(params: GetMessage$Params, context?: HttpContext): Observable<StrictHttpResponse<MailMessageDetailResponse>> {
    return getMessage(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar el detalle de un correo sincronizado.
   *
   * Devuelve los metadatos del correo y sus adjuntos con estado y sin identificadores internos de Gmail ni rutas locales. Responde 404 si no existe o la cuenta propietaria está fuera del alcance visible. Requiere rol READER o ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `getMessage$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  getMessage(params: GetMessage$Params, context?: HttpContext): Observable<MailMessageDetailResponse> {
    return this.getMessage$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailMessageDetailResponse>): MailMessageDetailResponse => r.body)
    );
  }

  /** Path part for operation `getSyncState()` */
  static readonly GetSyncStatePath = '/api/v1/mailbox/accounts/{id}/sync-state';

  /**
   * Consultar el estado de sincronización de la cuenta.
   *
   * Devuelve la última sincronización (marca de agua, fecha, resultado y correos nuevos) y si hay una sincronización en curso. Requiere rol READER o ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `getSyncState()` instead.
   *
   * This method doesn't expect any request body.
   */
  getSyncState$Response(params: GetSyncState$Params, context?: HttpContext): Observable<StrictHttpResponse<MailSyncStateResponse>> {
    return getSyncState(this.http, this.rootUrl, params, context);
  }
  /**
   * Consultar el estado de sincronización de la cuenta.
   *
   * Devuelve la última sincronización (marca de agua, fecha, resultado y correos nuevos) y si hay una sincronización en curso. Requiere rol READER o ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `getSyncState$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  getSyncState(params: GetSyncState$Params, context?: HttpContext): Observable<MailSyncStateResponse> {
    return this.getSyncState$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailSyncStateResponse>): MailSyncStateResponse => r.body)
    );
  }

  /** Path part for operation `listMessages()` */
  static readonly ListMessagesPath = '/api/v1/mailbox/accounts/{id}/messages';

  /**
   * Listar correos sincronizados de una cuenta.
   *
   * Devuelve los correos sincronizados paginados y ordenados por fecha e id descendentes, con filtros opcionales por remitente y asunto (contienen, sin distinguir mayúsculas) y rango inclusivo de fechas ISO-8601. Requiere rol READER o ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `listMessages()` instead.
   *
   * This method doesn't expect any request body.
   */
  listMessages$Response(params: ListMessages$Params, context?: HttpContext): Observable<StrictHttpResponse<MailMessagePageResponse>> {
    return listMessages(this.http, this.rootUrl, params, context);
  }
  /**
   * Listar correos sincronizados de una cuenta.
   *
   * Devuelve los correos sincronizados paginados y ordenados por fecha e id descendentes, con filtros opcionales por remitente y asunto (contienen, sin distinguir mayúsculas) y rango inclusivo de fechas ISO-8601. Requiere rol READER o ADMIN sobre el módulo 'mailbox'.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `listMessages$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  listMessages(params: ListMessages$Params, context?: HttpContext): Observable<MailMessagePageResponse> {
    return this.listMessages$Response(params, context).pipe(
      map((r: StrictHttpResponse<MailMessagePageResponse>): MailMessagePageResponse => r.body)
    );
  }

}
