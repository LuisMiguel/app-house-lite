import { HttpContext } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable, of, switchMap } from 'rxjs';

import type { CreateMailFilterRequest } from '../../core/api/generated/models/create-mail-filter-request';
import type { MailFilterAccountOptionResponse } from '../../core/api/generated/models/mail-filter-account-option-response';
import type { MailFilterExecutionPageResponse } from '../../core/api/generated/models/mail-filter-execution-page-response';
import type { MailFilterLimitsResponse } from '../../core/api/generated/models/mail-filter-limits-response';
import type { MailFilterMatchPageResponse } from '../../core/api/generated/models/mail-filter-match-page-response';
import type { MailFilterPageResponse } from '../../core/api/generated/models/mail-filter-page-response';
import type { MailFilterResponse } from '../../core/api/generated/models/mail-filter-response';
import type { MailFilterRunPageResponse } from '../../core/api/generated/models/mail-filter-run-page-response';
import type { MailFilterRunResponse } from '../../core/api/generated/models/mail-filter-run-response';
import type { MailFilterSummaryResponse } from '../../core/api/generated/models/mail-filter-summary-response';
import type { ProcessorResponse } from '../../core/api/generated/models/processor-response';
import type { UpdateMailFilterRequest } from '../../core/api/generated/models/update-mail-filter-request';
import { MailFiltersService } from '../../core/api/generated/services/mail-filters.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import type { MailFilterExecutionStatus } from './mail-filter-executions';

export interface MailFiltersListParams {
  readonly page: number;
  readonly size: number;
  readonly accountId?: number | null;
  readonly active?: boolean | null;
}

export interface MailFiltersExecutionsParams {
  readonly page: number;
  readonly size: number;
  readonly status?: MailFilterExecutionStatus | null;
}

export interface MailFiltersRunsParams {
  readonly page: number;
  readonly size: number;
}

@Injectable({ providedIn: 'root' })
export class MailFiltersApiService {
  private readonly mailFiltersService = inject(MailFiltersService);
  private readonly csrfToken = inject(CsrfTokenService);

  list(params: MailFiltersListParams, context?: HttpContext): Observable<MailFilterPageResponse> {
    const query: Parameters<MailFiltersService['list1']>[0] = {
      page: params.page,
      size: params.size,
    };
    if (params.accountId !== null && params.accountId !== undefined) {
      query.accountId = params.accountId;
    }
    if (params.active !== null && params.active !== undefined) {
      query.active = params.active;
    }
    return this.mailFiltersService.list1(query, context);
  }

  get(id: number, context?: HttpContext): Observable<MailFilterResponse> {
    return this.mailFiltersService.get2({ id }, context);
  }

  create(body: CreateMailFilterRequest, context?: HttpContext): Observable<MailFilterResponse> {
    return this.withCsrf((token) =>
      this.mailFiltersService.create1({ 'X-XSRF-TOKEN': token, body }, context),
    );
  }

  update(
    id: number,
    body: UpdateMailFilterRequest,
    context?: HttpContext,
  ): Observable<MailFilterResponse> {
    return this.withCsrf((token) =>
      this.mailFiltersService.update2({ id, 'X-XSRF-TOKEN': token, body }, context),
    );
  }

  remove(id: number, context?: HttpContext): Observable<void> {
    return this.withCsrf((token) =>
      this.mailFiltersService.delete1({ id, 'X-XSRF-TOKEN': token }, context),
    );
  }

  activate(id: number, context?: HttpContext): Observable<MailFilterResponse> {
    return this.withCsrf((token) =>
      this.mailFiltersService.activate({ id, 'X-XSRF-TOKEN': token }, context),
    );
  }

  deactivate(id: number, context?: HttpContext): Observable<MailFilterResponse> {
    return this.withCsrf((token) =>
      this.mailFiltersService.deactivate({ id, 'X-XSRF-TOKEN': token }, context),
    );
  }

  matches(
    id: number,
    page: number,
    size: number,
    context?: HttpContext,
  ): Observable<MailFilterMatchPageResponse> {
    return this.mailFiltersService.matches({ id, page, size }, context);
  }

  processors(context?: HttpContext): Observable<ProcessorResponse[]> {
    return this.mailFiltersService.processors({}, context);
  }

  accountOptions(context?: HttpContext): Observable<MailFilterAccountOptionResponse[]> {
    return this.mailFiltersService.accounts({}, context);
  }

  limits(context?: HttpContext): Observable<MailFilterLimitsResponse> {
    return this.mailFiltersService.settings({}, context);
  }

  summary(id: number, context?: HttpContext): Observable<MailFilterSummaryResponse> {
    return this.mailFiltersService.summary({ id }, context);
  }

  executions(
    id: number,
    params: MailFiltersExecutionsParams,
    context?: HttpContext,
  ): Observable<MailFilterExecutionPageResponse> {
    const query: Parameters<MailFiltersService['listExecutions']>[0] = {
      id,
      page: params.page,
      size: params.size,
    };
    if (params.status !== null && params.status !== undefined) {
      query.status = params.status;
    }
    return this.mailFiltersService.listExecutions(query, context);
  }

  runs(
    id: number,
    params: MailFiltersRunsParams,
    context?: HttpContext,
  ): Observable<MailFilterRunPageResponse> {
    return this.mailFiltersService.listRuns(
      { id, page: params.page, size: params.size },
      context,
    );
  }

  run(id: number, context?: HttpContext): Observable<MailFilterRunResponse> {
    return this.withCsrf((token) =>
      this.mailFiltersService.run({ id, 'X-XSRF-TOKEN': token }, context),
    );
  }

  reprocess(id: number, all: boolean, context?: HttpContext): Observable<MailFilterRunResponse> {
    return this.withCsrf((token) =>
      this.mailFiltersService.reprocess({ id, all, 'X-XSRF-TOKEN': token }, context),
    );
  }

  reprocessMessage(
    id: number,
    messageId: number,
    context?: HttpContext,
  ): Observable<MailFilterRunResponse> {
    return this.withCsrf((token) =>
      this.mailFiltersService.reprocessMessage(
        { id, messageId, 'X-XSRF-TOKEN': token },
        context,
      ),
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
