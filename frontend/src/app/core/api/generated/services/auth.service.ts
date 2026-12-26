/* tslint:disable */
/* eslint-disable */
import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';

import { BaseService } from '../base-service';
import { ApiConfiguration } from '../api-configuration';
import { StrictHttpResponse } from '../strict-http-response';

import { loginOauth2CodeGoogleGet } from '../fn/auth/login-oauth-2-code-google-get';
import { LoginOauth2CodeGoogleGet$Params } from '../fn/auth/login-oauth-2-code-google-get';
import { logout } from '../fn/auth/logout';
import { Logout$Params } from '../fn/auth/logout';
import { me } from '../fn/auth/me';
import { Me$Params } from '../fn/auth/me';
import { MeResponse } from '../models/me-response';
import { oauth2AuthorizationGoogleGet } from '../fn/auth/oauth-2-authorization-google-get';
import { Oauth2AuthorizationGoogleGet$Params } from '../fn/auth/oauth-2-authorization-google-get';

@Injectable({ providedIn: 'root' })
export class AuthService extends BaseService {
  constructor(config: ApiConfiguration, http: HttpClient) {
    super(config, http);
  }

  /** Path part for operation `logout()` */
  static readonly LogoutPath = '/api/v1/auth/logout';

  /**
   * Cerrar sesión.
   *
   * Invalida la sesión HTTP, limpia el contexto de seguridad y borra la cookie JSESSIONID. Requiere sesión autenticada y token CSRF válido: cabecera X-XSRF-TOKEN con el valor plano de la cookie XSRF-TOKEN. Responde 204 con sesión y CSRF válido, 401 sin sesión y 403 con CSRF_TOKEN_INVALID si el token falta o es inválido, conservando la sesión.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `logout()` instead.
   *
   * This method doesn't expect any request body.
   */
  logout$Response(params: Logout$Params, context?: HttpContext): Observable<StrictHttpResponse<void>> {
    return logout(this.http, this.rootUrl, params, context);
  }
  /**
   * Cerrar sesión.
   *
   * Invalida la sesión HTTP, limpia el contexto de seguridad y borra la cookie JSESSIONID. Requiere sesión autenticada y token CSRF válido: cabecera X-XSRF-TOKEN con el valor plano de la cookie XSRF-TOKEN. Responde 204 con sesión y CSRF válido, 401 sin sesión y 403 con CSRF_TOKEN_INVALID si el token falta o es inválido, conservando la sesión.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `logout$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  logout(params: Logout$Params, context?: HttpContext): Observable<void> {
    return this.logout$Response(params, context).pipe(
      map((r: StrictHttpResponse<void>): void => r.body)
    );
  }

  /** Path part for operation `me()` */
  static readonly MePath = '/api/v1/auth/me';

  /**
   * Usuario autenticado actual.
   *
   * Devuelve el usuario con sesión activa revalidando que siga APPROVED. Requiere cookie de sesión JSESSIONID; si el usuario no existe o no está aprobado responde 401.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `me()` instead.
   *
   * This method doesn't expect any request body.
   */
  me$Response(params?: Me$Params, context?: HttpContext): Observable<StrictHttpResponse<MeResponse>> {
    return me(this.http, this.rootUrl, params, context);
  }
  /**
   * Usuario autenticado actual.
   *
   * Devuelve el usuario con sesión activa revalidando que siga APPROVED. Requiere cookie de sesión JSESSIONID; si el usuario no existe o no está aprobado responde 401.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `me$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  me(params?: Me$Params, context?: HttpContext): Observable<MeResponse> {
    return this.me$Response(params, context).pipe(
      map((r: StrictHttpResponse<MeResponse>): MeResponse => r.body)
    );
  }

  /** Path part for operation `oauth2AuthorizationGoogleGet()` */
  static readonly Oauth2AuthorizationGoogleGetPath = '/oauth2/authorization/google';

  /**
   * Iniciar login con Google.
   *
   * Inicia el flujo Authorization Code + OIDC contra Google. Responde 302 hacia accounts.google.com; 403 con ErrorResponse si la configuración no permite iniciar el flujo.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `oauth2AuthorizationGoogleGet()` instead.
   *
   * This method doesn't expect any request body.
   */
  oauth2AuthorizationGoogleGet$Response(params?: Oauth2AuthorizationGoogleGet$Params, context?: HttpContext): Observable<StrictHttpResponse<void>> {
    return oauth2AuthorizationGoogleGet(this.http, this.rootUrl, params, context);
  }
  /**
   * Iniciar login con Google.
   *
   * Inicia el flujo Authorization Code + OIDC contra Google. Responde 302 hacia accounts.google.com; 403 con ErrorResponse si la configuración no permite iniciar el flujo.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `oauth2AuthorizationGoogleGet$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  oauth2AuthorizationGoogleGet(params?: Oauth2AuthorizationGoogleGet$Params, context?: HttpContext): Observable<void> {
    return this.oauth2AuthorizationGoogleGet$Response(params, context).pipe(
      map((r: StrictHttpResponse<void>): void => r.body)
    );
  }

  /** Path part for operation `loginOauth2CodeGoogleGet()` */
  static readonly LoginOauth2CodeGoogleGetPath = '/login/oauth2/code/google';

  /**
   * Callback OAuth2/OIDC de Google.
   *
   * Recibe el código de autorización de Google. Si el usuario está APPROVED redirige 302 a APP_FRONTEND_URL. Si se deniega redirige 302 a ${APP_FRONTEND_URL}/login?error=<código> con PENDING, REJECTED, DISABLED, DOMAIN_NOT_ALLOWED, EMAIL_NOT_VERIFIED o ERROR, sin dejar sesión válida y caducando la cookie JSESSIONID. Si falla el proveedor redirige 302 a ${APP_FRONTEND_URL}/login?error=ERROR. Ningún parámetro de la petición altera el destino.
   *
   * This method provides access to the full `HttpResponse`, allowing access to response headers.
   * To access only the response body, use `loginOauth2CodeGoogleGet()` instead.
   *
   * This method doesn't expect any request body.
   */
  loginOauth2CodeGoogleGet$Response(params?: LoginOauth2CodeGoogleGet$Params, context?: HttpContext): Observable<StrictHttpResponse<void>> {
    return loginOauth2CodeGoogleGet(this.http, this.rootUrl, params, context);
  }
  /**
   * Callback OAuth2/OIDC de Google.
   *
   * Recibe el código de autorización de Google. Si el usuario está APPROVED redirige 302 a APP_FRONTEND_URL. Si se deniega redirige 302 a ${APP_FRONTEND_URL}/login?error=<código> con PENDING, REJECTED, DISABLED, DOMAIN_NOT_ALLOWED, EMAIL_NOT_VERIFIED o ERROR, sin dejar sesión válida y caducando la cookie JSESSIONID. Si falla el proveedor redirige 302 a ${APP_FRONTEND_URL}/login?error=ERROR. Ningún parámetro de la petición altera el destino.
   *
   * This method provides access only to the response body.
   * To access the full response (for headers, for example), `loginOauth2CodeGoogleGet$Response()` instead.
   *
   * This method doesn't expect any request body.
   */
  loginOauth2CodeGoogleGet(params?: LoginOauth2CodeGoogleGet$Params, context?: HttpContext): Observable<void> {
    return this.loginOauth2CodeGoogleGet$Response(params, context).pipe(
      map((r: StrictHttpResponse<void>): void => r.body)
    );
  }

}
