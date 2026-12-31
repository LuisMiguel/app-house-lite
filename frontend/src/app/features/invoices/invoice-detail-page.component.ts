import { HttpContext, HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  input,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { TranslocoPipe, TranslocoService } from '@jsverse/transloco';

import { SKIP_ERROR_INTERCEPTOR } from '../../core/errors/error-context';
import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { LocalizedNumberPipe } from '../../core/i18n/localized-number.pipe';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import {
  INVOICES_LIST_URL,
  groupInvoiceLines,
  invoiceCurrency,
  invoiceLineGroupKey,
  invoiceLineTypeKey,
  invoiceSupplierKey,
  invoiceTypeKey,
  normalizeInvoiceDetail,
  type InvoiceDetail,
} from './invoice';
import { InvoicesApiService } from './invoices-api.service';

const LINE_COLUMNS = [
  'concept',
  'type',
  'quantity',
  'unit',
  'unitPrice',
  'discount',
  'periodEndDate',
  'limitQuantity',
  'taxBaseAmount',
  'vatRate',
  'vatAmount',
  'amount',
  'totalAmount',
] as const;

const DATE_TIME_FORMAT: Intl.DateTimeFormatOptions = {
  dateStyle: 'medium',
  timeStyle: 'short',
};

const DECIMAL_FORMAT: Intl.NumberFormatOptions = {
  maximumFractionDigits: 3,
};

const UNIT_PRICE_FORMAT: Intl.NumberFormatOptions = {
  maximumFractionDigits: 6,
};

function parseInvoiceRouteId(value: string): number | null {
  const trimmed = value.trim();
  if (!/^\d+$/.test(trimmed)) {
    return null;
  }
  const parsed = Number(trimmed);
  return Number.isSafeInteger(parsed) && parsed >= 1 ? parsed : null;
}

@Component({
  selector: 'app-invoice-detail-page',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    LoadingStateComponent,
    LocalizedDatePipe,
    LocalizedNumberPipe,
    MatButtonModule,
    MatTableModule,
    PageHeaderComponent,
    RouterLink,
    TranslocoPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="app-invoice-detail-page">
      <app-page-header titleKey="invoices.detail.title" subtitleKey="invoices.detail.subtitle">
        <a
          mat-button
          [routerLink]="listUrl"
          [attr.aria-label]="'invoices.states.backAria' | transloco"
        >
          {{ 'invoices.states.back' | transloco }}
        </a>
      </app-page-header>

      @if (loading()) {
        <app-loading-state labelKey="invoices.states.detailLoading" />
      } @else if (notFound()) {
        <div class="app-invoice-detail-page__not-found" role="status">
          <h2 class="app-invoice-detail-page__not-found-title">
            {{ 'invoices.states.notFound' | transloco }}
          </h2>
          <p class="app-invoice-detail-page__not-found-text">
            {{ 'invoices.states.notFoundDescription' | transloco }}
          </p>
          <a mat-stroked-button [routerLink]="listUrl">
            {{ 'invoices.states.back' | transloco }}
          </a>
        </div>
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="loadInvoice()" />
      } @else if (invoice(); as detail) {
        <section
          class="app-invoice-detail-page__section"
          aria-labelledby="invoice-header-title"
        >
          <h2 id="invoice-header-title" class="app-invoice-detail-page__section-title">
            {{ 'invoices.detail.headerTitle' | transloco }}
          </h2>
          <dl class="app-invoice-detail-page__grid">
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.invoiceNumber' | transloco }}</dt>
              <dd>{{ detail.invoiceNumber || emptyLabel() }}</dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.documentNumber' | transloco }}</dt>
              <dd>{{ detail.documentNumber ?? emptyLabel() }}</dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.supplier' | transloco }}</dt>
              <dd>{{ supplierKey(detail.supplierCode) | transloco }}</dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.issuerName' | transloco }}</dt>
              <dd>{{ detail.issuerName ?? emptyLabel() }}</dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.issuerTaxId' | transloco }}</dt>
              <dd>{{ detail.issuerTaxId ?? emptyLabel() }}</dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.invoiceType' | transloco }}</dt>
              <dd>{{ typeKey(detail.invoiceType) | transloco }}</dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.issueDate' | transloco }}</dt>
              <dd>
                @if (detail.issueDate) {
                  {{ detail.issueDate | localizedDate }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.expectedPaymentDate' | transloco }}</dt>
              <dd>
                @if (detail.expectedPaymentDate) {
                  {{ detail.expectedPaymentDate | localizedDate }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.billingPeriod' | transloco }}</dt>
              <dd>
                @if (detail.billingPeriodStart || detail.billingPeriodEnd) {
                  {{ detail.billingPeriodStart | localizedDate }} –
                  {{ detail.billingPeriodEnd | localizedDate }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.billedDays' | transloco }}</dt>
              <dd>
                @if (detail.billedDays !== null) {
                  {{ detail.billedDays | localizedNumber }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.holderName' | transloco }}</dt>
              <dd>{{ detail.holderName ?? emptyLabel() }}</dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.supplyAddress' | transloco }}</dt>
              <dd>{{ detail.supplyAddress ?? emptyLabel() }}</dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.contractedPlan' | transloco }}</dt>
              <dd>{{ detail.contractedPlan ?? emptyLabel() }}</dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.contractNumber' | transloco }}</dt>
              <dd>{{ detail.contractNumber ?? emptyLabel() }}</dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.peakPowerKw' | transloco }}</dt>
              <dd>
                @if (detail.peakPowerKw !== null) {
                  {{ detail.peakPowerKw | localizedNumber: decimalFormat }} kW
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.valleyPowerKw' | transloco }}</dt>
              <dd>
                @if (detail.valleyPowerKw !== null) {
                  {{ detail.valleyPowerKw | localizedNumber: decimalFormat }} kW
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.energyAmount' | transloco }}</dt>
              <dd>
                @if (detail.energyAmount !== null) {
                  {{ detail.energyAmount | localizedNumber: moneyOptions(detail.currency) }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.energyDiscountAmount' | transloco }}</dt>
              <dd>
                @if (detail.energyDiscountAmount !== null) {
                  {{
                    detail.energyDiscountAmount | localizedNumber: moneyOptions(detail.currency)
                  }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.regulatedChargesAmount' | transloco }}</dt>
              <dd>
                @if (detail.regulatedChargesAmount !== null) {
                  {{
                    detail.regulatedChargesAmount
                      | localizedNumber: moneyOptions(detail.currency)
                  }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.servicesOtherAmount' | transloco }}</dt>
              <dd>
                @if (detail.servicesOtherAmount !== null) {
                  {{
                    detail.servicesOtherAmount | localizedNumber: moneyOptions(detail.currency)
                  }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.vatAmount' | transloco }}</dt>
              <dd>
                @if (detail.vatAmount !== null) {
                  {{ detail.vatAmount | localizedNumber: moneyOptions(detail.currency) }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.totalAmount' | transloco }}</dt>
              <dd>
                @if (detail.totalAmount !== null) {
                  {{ detail.totalAmount | localizedNumber: moneyOptions(detail.currency) }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.paymentTotalAmount' | transloco }}</dt>
              <dd>
                @if (detail.paymentTotalAmount !== null) {
                  {{
                    detail.paymentTotalAmount
                      | localizedNumber: moneyOptions(detail.currency)
                  }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.currency' | transloco }}</dt>
              <dd>{{ detail.currency ?? emptyLabel() }}</dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.createdAt' | transloco }}</dt>
              <dd>
                @if (detail.createdAt) {
                  {{ detail.createdAt | localizedDate: dateTimeFormat }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
            <div class="app-invoice-detail-page__field">
              <dt>{{ 'invoices.detail.ownerGroupId' | transloco }}</dt>
              <dd>
                @if (detail.ownerGroupId !== null) {
                  {{ detail.ownerGroupId }}
                } @else {
                  {{ emptyLabel() }}
                }
              </dd>
            </div>
          </dl>
        </section>

        @if (detail.waterDetail; as water) {
          <section
            class="app-invoice-detail-page__section"
            aria-labelledby="invoice-water-title"
          >
            <h2 id="invoice-water-title" class="app-invoice-detail-page__section-title">
              {{ 'invoices.waterDetail.title' | transloco }}
            </h2>
            <dl class="app-invoice-detail-page__grid">
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.billingPeriodLabel' | transloco }}</dt>
                <dd>{{ water.billingPeriodLabel ?? emptyLabel() }}</dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.meterNumber' | transloco }}</dt>
                <dd>{{ water.meterNumber ?? emptyLabel() }}</dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.caliber' | transloco }}</dt>
                <dd>{{ water.caliber ?? emptyLabel() }}</dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.maxFlowM3h' | transloco }}</dt>
                <dd>
                  @if (water.maxFlowM3h !== null) {
                    {{ water.maxFlowM3h | localizedNumber: decimalFormat }}
                    {{ 'invoices.waterDetail.units.maxFlow' | transloco }}
                  } @else {
                    {{ emptyLabel() }}
                  }
                </dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.meterType' | transloco }}</dt>
                <dd>{{ water.meterType ?? emptyLabel() }}</dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.previousReading' | transloco }}</dt>
                <dd>
                  @if (water.previousReading !== null) {
                    {{ water.previousReading | localizedNumber: decimalFormat }}
                    {{ 'invoices.waterDetail.units.volume' | transloco }}
                  } @else {
                    {{ emptyLabel() }}
                  }
                </dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.previousReadingDate' | transloco }}</dt>
                <dd>
                  @if (water.previousReadingDate) {
                    {{ water.previousReadingDate | localizedDate }}
                  } @else {
                    {{ emptyLabel() }}
                  }
                </dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.currentReading' | transloco }}</dt>
                <dd>
                  @if (water.currentReading !== null) {
                    {{ water.currentReading | localizedNumber: decimalFormat }}
                    {{ 'invoices.waterDetail.units.volume' | transloco }}
                  } @else {
                    {{ emptyLabel() }}
                  }
                </dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.currentReadingDate' | transloco }}</dt>
                <dd>
                  @if (water.currentReadingDate) {
                    {{ water.currentReadingDate | localizedDate }}
                  } @else {
                    {{ emptyLabel() }}
                  }
                </dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.consumptionM3' | transloco }}</dt>
                <dd>
                  @if (water.consumptionM3 !== null) {
                    {{ water.consumptionM3 | localizedNumber: decimalFormat }}
                    {{ 'invoices.waterDetail.units.consumption' | transloco }}
                  } @else {
                    {{ emptyLabel() }}
                  }
                </dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.readingType' | transloco }}</dt>
                <dd>{{ water.readingType ?? emptyLabel() }}</dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.billedDays' | transloco }}</dt>
                <dd>
                  @if (water.billedDays !== null) {
                    {{ water.billedDays | localizedNumber }}
                  } @else {
                    {{ emptyLabel() }}
                  }
                </dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.tariff' | transloco }}</dt>
                <dd>{{ water.tariff ?? emptyLabel() }}</dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.category' | transloco }}</dt>
                <dd>{{ water.category ?? emptyLabel() }}</dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.mainActivity' | transloco }}</dt>
                <dd>{{ water.mainActivity ?? emptyLabel() }}</dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.users' | transloco }}</dt>
                <dd>
                  @if (water.users !== null) {
                    {{ water.users | localizedNumber }}
                  } @else {
                    {{ emptyLabel() }}
                  }
                </dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.averageDailyConsumptionM3' | transloco }}</dt>
                <dd>
                  @if (water.averageDailyConsumptionM3 !== null) {
                    {{ water.averageDailyConsumptionM3 | localizedNumber: decimalFormat }}
                    {{ 'invoices.waterDetail.units.dailyConsumption' | transloco }}
                  } @else {
                    {{ emptyLabel() }}
                  }
                </dd>
              </div>
              <div class="app-invoice-detail-page__field">
                <dt>{{ 'invoices.waterDetail.averageDailyAmount' | transloco }}</dt>
                <dd>
                  @if (water.averageDailyAmount !== null) {
                    {{
                      water.averageDailyAmount
                        | localizedNumber: moneyOptions(detail.currency)
                    }}
                  } @else {
                    {{ emptyLabel() }}
                  }
                </dd>
              </div>
            </dl>
          </section>
        }

        <section
          class="app-invoice-detail-page__section"
          aria-labelledby="invoice-lines-title"
        >
          <h2 id="invoice-lines-title" class="app-invoice-detail-page__section-title">
            {{ 'invoices.detail.linesTitle' | transloco }}
          </h2>
          @if (groups().length === 0) {
            <app-empty-state messageKey="invoices.lines.empty" />
          } @else {
            @for (group of groups(); track group.id) {
              <section
                class="app-invoice-detail-page__group"
                [attr.aria-labelledby]="'invoice-lines-' + group.id"
              >
                <h3
                  class="app-invoice-detail-page__group-title"
                  [id]="'invoice-lines-' + group.id"
                >
                  {{ groupKey(group.id) | transloco }}
                </h3>
                <div class="app-invoice-detail-page__lines-wrapper" tabindex="0">
                  <table
                    mat-table
                    class="app-invoice-detail-page__table"
                    [dataSource]="group.lines"
                    [attr.aria-label]="'invoices.lines.tableLabel' | transloco"
                  >
                    <ng-container matColumnDef="concept">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.concept' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        {{ line.concept || emptyLabel() }}
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="type">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.type' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        {{ lineTypeKey(line.lineType) | transloco }}
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="quantity">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.quantity' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        @if (line.quantity !== null) {
                          {{ line.quantity | localizedNumber: decimalFormat }}
                        } @else {
                          {{ emptyLabel() }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="unit">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.unit' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        {{ line.unit ?? emptyLabel() }}
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="unitPrice">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.unitPrice' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        @if (line.unitPrice !== null) {
                          {{ line.unitPrice | localizedNumber: unitPriceFormat }}
                        } @else {
                          {{ emptyLabel() }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="discount">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.discount' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        @if (line.discountPercent !== null) {
                          {{ line.discountPercent | localizedNumber: decimalFormat }}%
                        } @else {
                          {{ emptyLabel() }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="periodEndDate">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.periodEndDate' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        @if (line.periodEndDate) {
                          {{ line.periodEndDate | localizedDate }}
                        } @else {
                          {{ emptyLabel() }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="limitQuantity">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.limitQuantity' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        @if (line.limitQuantity !== null) {
                          {{ line.limitQuantity | localizedNumber: decimalFormat }}
                        } @else {
                          {{ emptyLabel() }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="taxBaseAmount">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.taxBaseAmount' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        @if (line.taxBaseAmount !== null) {
                          {{
                            line.taxBaseAmount
                              | localizedNumber: moneyOptions(detail.currency)
                          }}
                        } @else {
                          {{ emptyLabel() }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="vatRate">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.vatRate' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        @if (line.vatRate !== null) {
                          {{ line.vatRate | localizedNumber: decimalFormat }}%
                        } @else {
                          {{ emptyLabel() }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="vatAmount">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.vatAmount' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        @if (line.vatAmount !== null) {
                          {{
                            line.vatAmount
                              | localizedNumber: moneyOptions(detail.currency)
                          }}
                        } @else {
                          {{ emptyLabel() }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="amount">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.amount' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        @if (line.amount !== null) {
                          {{
                            line.amount
                              | localizedNumber: moneyOptions(detail.currency)
                          }}
                        } @else {
                          {{ emptyLabel() }}
                        }
                      </td>
                    </ng-container>
                    <ng-container matColumnDef="totalAmount">
                      <th mat-header-cell *matHeaderCellDef scope="col">
                        {{ 'invoices.lines.totalAmount' | transloco }}
                      </th>
                      <td
                        mat-cell
                        *matCellDef="let line"
                        class="app-invoice-detail-page__cell--wrap"
                      >
                        @if (line.totalAmount !== null) {
                          {{
                            line.totalAmount
                              | localizedNumber: moneyOptions(detail.currency)
                          }}
                        } @else {
                          {{ emptyLabel() }}
                        }
                      </td>
                    </ng-container>
                    <tr mat-header-row *matHeaderRowDef="lineColumns"></tr>
                    <tr mat-row *matRowDef="let line; columns: lineColumns"></tr>
                  </table>
                </div>
              </section>
            }
          }
        </section>
      }
    </section>
  `,
  styles: `
    .app-invoice-detail-page {
      display: flex;
      flex-direction: column;
      gap: 1.5rem;
      min-width: 0;
    }

    .app-invoice-detail-page__section {
      min-width: 0;
    }

    .app-invoice-detail-page__section-title {
      margin: 0 0 0.75rem;
      font-size: 1.125rem;
      line-height: 1.5rem;
      font-weight: 600;
    }

    .app-invoice-detail-page__grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(10rem, 1fr));
      gap: 0.75rem;
      margin: 0;
      min-width: 0;
    }

    .app-invoice-detail-page__field {
      min-width: 0;
      padding: 0.5rem 0.75rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
    }

    .app-invoice-detail-page__field dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-invoice-detail-page__field dd {
      margin: 0.25rem 0 0;
      overflow-wrap: anywhere;
    }

    .app-invoice-detail-page__group {
      margin-bottom: 1.25rem;
      min-width: 0;
    }

    .app-invoice-detail-page__group-title {
      margin: 0 0 0.5rem;
      font-size: 1rem;
      line-height: 1.5rem;
      font-weight: 600;
    }

    .app-invoice-detail-page__lines-wrapper {
      min-width: 0;
      overflow-x: auto;
    }

    .app-invoice-detail-page__table {
      width: 100%;
    }

    .app-invoice-detail-page__cell--wrap {
      overflow-wrap: anywhere;
    }

    .app-invoice-detail-page__not-found {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 0.75rem;
      padding: 2rem 1rem;
      text-align: center;
      min-width: 0;
    }

    .app-invoice-detail-page__not-found-title {
      margin: 0;
      font-size: 1.125rem;
    }

    .app-invoice-detail-page__not-found-text {
      margin: 0;
      overflow-wrap: anywhere;
    }
  `,
})
export class InvoiceDetailPageComponent implements OnInit {
  readonly id = input.required<string>();

  private readonly api = inject(InvoicesApiService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly transloco = inject(TranslocoService);

  protected readonly listUrl = INVOICES_LIST_URL;
  protected readonly lineColumns = LINE_COLUMNS;
  protected readonly decimalFormat = DECIMAL_FORMAT;
  protected readonly unitPriceFormat = UNIT_PRICE_FORMAT;
  protected readonly dateTimeFormat = DATE_TIME_FORMAT;
  protected readonly supplierKey = invoiceSupplierKey;
  protected readonly typeKey = invoiceTypeKey;
  protected readonly lineTypeKey = invoiceLineTypeKey;
  protected readonly groupKey = invoiceLineGroupKey;

  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly notFound = signal(false);
  protected readonly invoice = signal<InvoiceDetail | null>(null);

  private readonly routeId = computed(() => parseInvoiceRouteId(this.id()));
  protected readonly groups = computed(() => groupInvoiceLines(this.invoice()?.lines ?? []));

  ngOnInit(): void {
    this.loadInvoice();
  }

  protected loadInvoice(): void {
    const id = this.routeId();
    this.errorKey.set(null);
    this.notFound.set(false);
    if (id === null) {
      this.invoice.set(null);
      this.loading.set(false);
      this.notFound.set(true);
      return;
    }
    this.loading.set(true);
    this.invoice.set(null);
    this.api
      .get(id, new HttpContext().set(SKIP_ERROR_INTERCEPTOR, true))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (raw) => {
          const detail = normalizeInvoiceDetail(raw);
          if (detail === null) {
            this.invoice.set(null);
            this.notFound.set(true);
          } else {
            this.invoice.set(detail);
          }
          this.loading.set(false);
        },
        error: (error: unknown) => {
          this.invoice.set(null);
          if (error instanceof HttpErrorResponse && error.status === 404) {
            this.notFound.set(true);
          } else {
            this.errorKey.set('invoices.states.detailLoadError');
          }
          this.loading.set(false);
        },
      });
  }

  protected emptyLabel(): string {
    return this.transloco.translate('invoices.values.empty');
  }

  protected moneyOptions(currency: string | null): Intl.NumberFormatOptions {
    return { style: 'currency', currency: invoiceCurrency(currency) };
  }
}
