import { HttpContext } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable, of, switchMap } from 'rxjs';

import type { AuthorizationUrlResponse } from '../../core/api/generated/models/authorization-url-response';
import type { CreateMailAccountRequest } from '../../core/api/generated/models/create-mail-account-request';
import type { MailAccountPageResponse } from '../../core/api/generated/models/mail-account-page-response';
import type { MailAccountResponse } from '../../core/api/generated/models/mail-account-response';
import type { UpdateMailAccountRequest } from '../../core/api/generated/models/update-mail-account-request';
import { MailboxService } from '../../core/api/generated/services/mailbox.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';

@Injectable({ providedIn: 'root' })
export class MailboxApiService {
  private readonly mailboxService = inject(MailboxService);
  private readonly csrfToken = inject(CsrfTokenService);

  list(page: number, size: number, context?: HttpContext): Observable<MailAccountPageResponse> {
    return this.mailboxService.list({ page, size }, context);
  }

  get(id: number, context?: HttpContext): Observable<MailAccountResponse> {
    return this.mailboxService.get1({ id }, context);
  }

  create(
    body: CreateMailAccountRequest,
    context?: HttpContext,
  ): Observable<MailAccountResponse> {
    return this.withCsrf((token) =>
      this.mailboxService.create({ 'X-XSRF-TOKEN': token, body }, context),
    );
  }

  update(
    id: number,
    body: UpdateMailAccountRequest,
    context?: HttpContext,
  ): Observable<MailAccountResponse> {
    return this.withCsrf((token) =>
      this.mailboxService.update1({ id, 'X-XSRF-TOKEN': token, body }, context),
    );
  }

  remove(id: number, context?: HttpContext): Observable<void> {
    return this.withCsrf((token) =>
      this.mailboxService.delete({ id, 'X-XSRF-TOKEN': token }, context),
    );
  }

  authorize(id: number, context?: HttpContext): Observable<AuthorizationUrlResponse> {
    return this.withCsrf((token) =>
      this.mailboxService.authorize({ id, 'X-XSRF-TOKEN': token }, context),
    );
  }

  private withCsrf<T>(request: (token: string) => Observable<T>): Observable<T> {
    return this.resolveCsrfToken().pipe(switchMap((token) => request(token)));
  }

  private resolveCsrfToken(): Observable<string> {
    const token = this.csrfToken.getToken();
    if (token !== null) {
      return of(token);
    }
    return this.csrfToken.refresh().pipe(map(() => this.csrfToken.getToken() ?? ''));
  }
}
