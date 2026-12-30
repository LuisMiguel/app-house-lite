/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';

import { BaseService } from '../base-service';
import { ApiConfiguration } from '../api-configuration';
import { StrictHttpResponse } from '../strict-http-response';

import { callback } from '../fn/mail-o-auth-callback-controller/callback';
import { Callback$Params } from '../fn/mail-o-auth-callback-controller/callback';

@Injectable({ providedIn: 'root' })
export class MailOAuthCallbackControllerService extends BaseService {
  constructor(config: ApiConfiguration, http: HttpClient) {
    super(config, http);
  }

  /** Path part for operation `callback()` */
  static readonly CallbackPath = '/api/v1/mailbox/oauth/callback';

  /**
   * Callback OAuth2 de Google para una cuenta de correo.
   *
   * Endpoint público que valida el state de un solo uso contra la sesión, intercambia el código, obtiene el email del perfil de Gmail y exige que coincida sin distinguir mayúsculas con el email registrado de la cuenta (si no coincide registra MAIL_ACCOUNT_EMAIL_MISMATCH y responde ERROR); si coincide, cifra el refresh token y pasa la cuenta a CONNECTED (o DENIED/ERROR). Responde siempre 302 a ${APP_FRONTEND_URL}/mantenimiento/correo?result=<CONNECTED|DENIED|ERROR>&account=<id o vacío>.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `callback()` instead.
   *
   * This method doesn't expect any request body.
   */
  callback$Response(params?: Callback$Params, context?: HttpContext): Observable<StrictHttpResponse<void>> {
    return callback(this.http, this.rootUrl, params, context);
  }
  /**
   * Callback OAuth2 de Google para una cuenta de correo.
   *
   * Endpoint público que valida el state de un solo uso contra la sesión, intercambia el código, obtiene el email del perfil de Gmail y exige que coincida sin distinguir mayúsculas con el email registrado de la cuenta (si no coincide registra MAIL_ACCOUNT_EMAIL_MISMATCH y responde ERROR); si coincide, cifra el refresh token y pasa la cuenta a CONNECTED (o DENIED/ERROR). Responde siempre 302 a ${APP_FRONTEND_URL}/mantenimiento/correo?result=<CONNECTED|DENIED|ERROR>&account=<id o vacío>.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `callback$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  callback(params?: Callback$Params, context?: HttpContext): Observable<void> {
    return this.callback$Response(params, context).pipe(
      map((r: StrictHttpResponse<void>): void => r.body)
    );
  }

}
