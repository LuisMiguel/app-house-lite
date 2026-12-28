import { HttpContext } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable, of, switchMap } from 'rxjs';

import type { AuthorizationUrlResponse } from '../../core/api/generated/models/authorization-url-response';
import type { CreateMailAccountRequest } from '../../core/api/generated/models/create-mail-account-request';
import type { MailAccountPageResponse } from '../../core/api/generated/models/mail-account-page-response';
import type { MailAccountResponse } from '../../core/api/generated/models/mail-account-response';
import type { MailMessageDetailResponse } from '../../core/api/generated/models/mail-message-detail-response';
import type { MailMessagePageResponse } from '../../core/api/generated/models/mail-message-page-response';
import type { MailSyncStateResponse } from '../../core/api/generated/models/mail-sync-state-response';
import type { UpdateMailAccountRequest } from '../../core/api/generated/models/update-mail-account-request';
import { MailboxService } from '../../core/api/generated/services/mailbox.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import type { MailMessagesApiQuery } from './mail-messages-query';

const ACCOUNTS_PAGE_SIZE = 100;
const MAX_ACCOUNTS_PAGES = 20;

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

  listAllAccounts(context?: HttpContext): Observable<MailAccountResponse[]> {
    const accounts: MailAccountResponse[] = [];
    const loadPage = (page: number): Observable<MailAccountResponse[]> =>
      this.mailboxService.list({ page, size: ACCOUNTS_PAGE_SIZE }, context).pipe(
        switchMap((response) => {
          const content = response.content ?? [];
          for (const account of content) {
            accounts.push(account);
          }
          const nextPage = page + 1;
          const totalElements = response.totalElements;
          const total =
            typeof totalElements === 'number' &&
            Number.isSafeInteger(totalElements) &&
            totalElements >= 0
              ? totalElements
              : null;
          const totalPages = response.totalPages;
          const pageCount =
            typeof totalPages === 'number' && Number.isSafeInteger(totalPages) && totalPages > 0
              ? totalPages
              : null;
          const reachedTotal = total !== null && accounts.length >= total;
          const reachedLastPage = pageCount !== null && nextPage >= pageCount;
          const noMetadataAndShortPage =
            total === null && pageCount === null && content.length < ACCOUNTS_PAGE_SIZE;
          const reachedPageLimit = nextPage >= MAX_ACCOUNTS_PAGES;
          if (
            content.length === 0 ||
            reachedTotal ||
            reachedLastPage ||
            noMetadataAndShortPage ||
            reachedPageLimit
          ) {
            return of(accounts);
          }
          return loadPage(nextPage);
        }),
      );
    return loadPage(0);
  }

  listMessages(
    accountId: number,
    query: MailMessagesApiQuery,
    context?: HttpContext,
  ): Observable<MailMessagePageResponse> {
    const params: Parameters<MailboxService['listMessages']>[0] = {
      id: accountId,
      page: query.page,
      size: query.size,
    };
    if (query.sender !== undefined) {
      params.sender = query.sender;
    }
    if (query.subject !== undefined) {
      params.subject = query.subject;
    }
    if (query.from !== undefined) {
      params.from = query.from;
    }
    if (query.to !== undefined) {
      params.to = query.to;
    }
    return this.mailboxService.listMessages(params, context);
  }

  getMessage(id: number, context?: HttpContext): Observable<MailMessageDetailResponse> {
    return this.mailboxService.getMessage({ id }, context);
  }

  getSyncState(accountId: number, context?: HttpContext): Observable<MailSyncStateResponse> {
    return this.mailboxService.getSyncState({ id: accountId }, context);
  }

  triggerSync(accountId: number, context?: HttpContext): Observable<void> {
    return this.withCsrf((token) =>
      this.mailboxService.triggerSync({ id: accountId, 'X-XSRF-TOKEN': token }, context),
    );
  }

  downloadAttachment(id: number, context?: HttpContext): Observable<Blob> {
    return this.withCsrf((token) =>
      this.mailboxService
        .downloadAttachment$Response({ id, 'X-XSRF-TOKEN': token }, context)
        .pipe(map((response) => response.body)),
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
