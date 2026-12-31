import { HttpContext } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import type { Observable } from 'rxjs';

import type { InvoiceDetailResponse } from '../../core/api/generated/models/invoice-detail-response';
import type { InvoicePageResponse } from '../../core/api/generated/models/invoice-page-response';
import { InvoicesService } from '../../core/api/generated/services/invoices.service';

export interface InvoicesListParams {
  readonly page: number;
  readonly size: number;
  readonly supplier?: string | null;
  readonly invoiceNumber?: string | null;
  readonly documentNumber?: string | null;
  readonly from?: string | null;
  readonly to?: string | null;
}

function normalizeQueryValue(value: string | null | undefined): string | null {
  if (typeof value !== 'string') {
    return null;
  }
  const trimmed = value.trim();
  return trimmed.length > 0 ? trimmed : null;
}

@Injectable({ providedIn: 'root' })
export class InvoicesApiService {
  private readonly invoicesService = inject(InvoicesService);

  list(params: InvoicesListParams, context?: HttpContext): Observable<InvoicePageResponse> {
    const query: Parameters<InvoicesService['list5']>[0] = {
      page: params.page,
      size: params.size,
    };
    const supplier = normalizeQueryValue(params.supplier);
    if (supplier !== null) {
      query.supplier = supplier;
    }
    const invoiceNumber = normalizeQueryValue(params.invoiceNumber);
    if (invoiceNumber !== null) {
      query.invoiceNumber = invoiceNumber;
    }
    const documentNumber = normalizeQueryValue(params.documentNumber);
    if (documentNumber !== null) {
      query.documentNumber = documentNumber;
    }
    const from = normalizeQueryValue(params.from);
    if (from !== null) {
      query.from = from;
    }
    const to = normalizeQueryValue(params.to);
    if (to !== null) {
      query.to = to;
    }
    return this.invoicesService.list5(query, context);
  }

  get(id: number, context?: HttpContext): Observable<InvoiceDetailResponse> {
    return this.invoicesService.get5({ id }, context);
  }
}
