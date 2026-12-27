import { HttpContext } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import type { Observable } from 'rxjs';

import type { AccessLogPageResponse } from '../../core/api/generated/models/access-log-page-response';
import type { AuditLogPageResponse } from '../../core/api/generated/models/audit-log-page-response';
import { AuditService } from '../../core/api/generated/services/audit.service';
import type { AccessLogType } from './audit-catalog';

export interface AccessLogsParams {
  readonly userId?: number | null;
  readonly type?: AccessLogType | null;
  readonly from?: string | null;
  readonly to?: string | null;
  readonly page: number;
  readonly size: number;
}

export interface AuditLogsParams {
  readonly userId?: number | null;
  readonly action?: string | null;
  readonly from?: string | null;
  readonly to?: string | null;
  readonly page: number;
  readonly size: number;
}

@Injectable({ providedIn: 'root' })
export class LogsApiService {
  private readonly auditService = inject(AuditService);

  access(params: AccessLogsParams, context?: HttpContext): Observable<AccessLogPageResponse> {
    return this.auditService.list6(
      {
        ...(params.userId !== null && params.userId !== undefined
          ? { userId: params.userId }
          : {}),
        ...(params.type !== null && params.type !== undefined ? { type: params.type } : {}),
        ...(params.from !== null && params.from !== undefined ? { from: params.from } : {}),
        ...(params.to !== null && params.to !== undefined ? { to: params.to } : {}),
        page: params.page,
        size: params.size,
      },
      context,
    );
  }

  audit(params: AuditLogsParams, context?: HttpContext): Observable<AuditLogPageResponse> {
    return this.auditService.list5(
      {
        ...(params.userId !== null && params.userId !== undefined
          ? { userId: params.userId }
          : {}),
        ...(params.action !== null && params.action !== undefined
          ? { action: params.action }
          : {}),
        ...(params.from !== null && params.from !== undefined ? { from: params.from } : {}),
        ...(params.to !== null && params.to !== undefined ? { to: params.to } : {}),
        page: params.page,
        size: params.size,
      },
      context,
    );
  }
}
