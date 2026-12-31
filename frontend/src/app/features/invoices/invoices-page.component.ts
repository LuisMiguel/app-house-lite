import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  type AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  type ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, type PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';

import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { LocalizedNumberPipe } from '../../core/i18n/localized-number.pipe';
import { ViewportService } from '../../core/layout/viewport.service';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import {
  DEFAULT_INVOICE_PAGE_SIZE,
  INVOICE_DOCUMENT_NUMBER_MAX_LENGTH,
  INVOICE_NUMBER_MAX_LENGTH,
  INVOICE_PAGE_SIZE_OPTIONS,
  INVOICE_SUPPLIERS,
  invoiceCurrency,
  invoiceDetailUrl,
  invoiceSupplierKey,
  invoiceTypeKey,
  normalizeInvoicePage,
  type InvoiceSummary,
} from './invoice';
import { InvoicesApiService } from './invoices-api.service';

const DISPLAYED_COLUMNS = [
  'number',
  'supplier',
  'type',
  'issueDate',
  'billingPeriod',
  'total',
  'paymentTotal',
  'actions',
] as const;

type InvoicesFiltersForm = FormGroup<{
  supplier: FormControl<string | null>;
  invoiceNumber: FormControl<string>;
  documentNumber: FormControl<string>;
  from: FormControl<string>;
  to: FormControl<string>;
}>;

interface InvoiceListFilters {
  readonly supplier: string | null;
  readonly invoiceNumber: string | null;
  readonly documentNumber: string | null;
  readonly from: string | null;
  readonly to: string | null;
}

const EMPTY_FILTERS: InvoiceListFilters = {
  supplier: null,
  invoiceNumber: null,
  documentNumber: null,
  from: null,
  to: null,
};

function rangeValidator(group: AbstractControl): ValidationErrors | null {
  const from: unknown = group.get('from')?.value;
  const to: unknown = group.get('to')?.value;
  if (typeof from !== 'string' || typeof to !== 'string' || from === '' || to === '') {
    return null;
  }
  return from > to ? { range: true } : null;
}

function normalizeText(value: string): string | null {
  const trimmed = value.trim();
  return trimmed.length > 0 ? trimmed : null;
}

@Component({
  selector: 'app-invoices-page',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    LoadingStateComponent,
    LocalizedDatePipe,
    LocalizedNumberPipe,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatPaginatorModule,
    MatSelectModule,
    MatTableModule,
    PageHeaderComponent,
    ReactiveFormsModule,
    RouterLink,
    TranslocoPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="app-invoices-page">
      <app-page-header titleKey="invoices.title" subtitleKey="invoices.subtitle" />

      <form
        class="app-invoices-page__filters"
        [formGroup]="form"
        [attr.aria-label]="'invoices.filters.label' | transloco"
        (ngSubmit)="submitFilters()"
        novalidate
      >
        <div class="app-invoices-page__filter-field">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'invoices.suppliers.label' | transloco }}</mat-label>
            <mat-select
              formControlName="supplier"
              [attr.aria-label]="'invoices.filters.supplierAria' | transloco"
            >
              <mat-option [value]="null">{{ 'invoices.suppliers.all' | transloco }}</mat-option>
              @for (supplier of suppliers; track supplier) {
                <mat-option [value]="supplier">{{ supplierKey(supplier) | transloco }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
        </div>

        <div class="app-invoices-page__filter-field">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'invoices.filters.invoiceNumber' | transloco }}</mat-label>
            <input
              matInput
              type="text"
              autocomplete="off"
              formControlName="invoiceNumber"
              [attr.aria-label]="'invoices.filters.invoiceNumber' | transloco"
            />
          </mat-form-field>
          @if (
            form.controls.invoiceNumber.hasError('maxlength') &&
            (form.controls.invoiceNumber.touched || submitted())
          ) {
            <p class="app-invoices-page__filter-error" role="alert">
              {{
                'invoices.filters.invoiceNumberTooLong'
                  | transloco: { max: maxInvoiceNumberLength }
              }}
            </p>
          }
        </div>

        <div class="app-invoices-page__filter-field">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'invoices.filters.documentNumber' | transloco }}</mat-label>
            <input
              matInput
              type="text"
              autocomplete="off"
              formControlName="documentNumber"
              [attr.aria-label]="'invoices.filters.documentNumber' | transloco"
            />
          </mat-form-field>
          @if (
            form.controls.documentNumber.hasError('maxlength') &&
            (form.controls.documentNumber.touched || submitted())
          ) {
            <p class="app-invoices-page__filter-error" role="alert">
              {{
                'invoices.filters.documentNumberTooLong'
                  | transloco: { max: maxDocumentNumberLength }
              }}
            </p>
          }
        </div>

        <div class="app-invoices-page__filter-field">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'invoices.filters.from' | transloco }}</mat-label>
            <input
              matInput
              type="date"
              formControlName="from"
              [attr.aria-label]="'invoices.filters.fromAria' | transloco"
            />
          </mat-form-field>
        </div>

        <div class="app-invoices-page__filter-field">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'invoices.filters.to' | transloco }}</mat-label>
            <input
              matInput
              type="date"
              formControlName="to"
              [attr.aria-label]="'invoices.filters.toAria' | transloco"
            />
          </mat-form-field>
        </div>

        @if (
          form.hasError('range') &&
          (form.controls.from.touched || form.controls.to.touched || submitted())
        ) {
          <p
            class="app-invoices-page__filter-error app-invoices-page__filter-error--range"
            role="alert"
          >
            {{ 'invoices.filters.rangeError' | transloco }}
          </p>
        }

        <div class="app-invoices-page__filter-actions">
          <button mat-flat-button type="submit">
            {{ 'invoices.filters.apply' | transloco }}
          </button>
          <button mat-stroked-button type="button" (click)="clearFilters()">
            {{ 'invoices.filters.clear' | transloco }}
          </button>
        </div>
      </form>

      @if (loading()) {
        <app-loading-state labelKey="invoices.states.loading" />
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="loadInvoices()" />
      } @else if (rows().length === 0) {
        <app-empty-state
          [messageKey]="
            hasActiveFilters() ? 'invoices.table.emptyFiltered' : 'invoices.table.empty'
          "
        />
      } @else {
        @if (viewport.isDesktop()) {
          <div class="app-invoices-page__table-wrapper">
            <table
              mat-table
              class="app-invoices-page__table"
              [dataSource]="rows()"
              [attr.aria-label]="'invoices.table.label' | transloco"
            >
              <ng-container matColumnDef="number">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'invoices.table.number' | transloco }}
                </th>
                <td mat-cell *matCellDef="let invoice" class="app-invoices-page__cell--wrap">
                  {{ invoiceLabel(invoice) }}
                </td>
              </ng-container>
              <ng-container matColumnDef="supplier">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'invoices.table.supplier' | transloco }}
                </th>
                <td mat-cell *matCellDef="let invoice" class="app-invoices-page__cell--wrap">
                  {{ supplierKey(invoice.supplierCode) | transloco }}
                </td>
              </ng-container>
              <ng-container matColumnDef="type">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'invoices.table.type' | transloco }}
                </th>
                <td mat-cell *matCellDef="let invoice" class="app-invoices-page__cell--wrap">
                  {{ typeKey(invoice.invoiceType) | transloco }}
                </td>
              </ng-container>
              <ng-container matColumnDef="issueDate">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'invoices.table.issueDate' | transloco }}
                </th>
                <td mat-cell *matCellDef="let invoice" class="app-invoices-page__cell--wrap">
                  @if (invoice.issueDate) {
                    {{ invoice.issueDate | localizedDate }}
                  } @else {
                    {{ 'invoices.values.empty' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="billingPeriod">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'invoices.table.billingPeriod' | transloco }}
                </th>
                <td mat-cell *matCellDef="let invoice" class="app-invoices-page__cell--wrap">
                  @if (invoice.billingPeriodStart || invoice.billingPeriodEnd) {
                    {{ invoice.billingPeriodStart | localizedDate }} –
                    {{ invoice.billingPeriodEnd | localizedDate }}
                  } @else {
                    {{ 'invoices.values.empty' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="total">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'invoices.table.total' | transloco }}
                </th>
                <td mat-cell *matCellDef="let invoice" class="app-invoices-page__cell--wrap">
                  @if (invoice.totalAmount !== null) {
                    {{ invoice.totalAmount | localizedNumber: moneyOptions(invoice.currency) }}
                  } @else {
                    {{ 'invoices.values.empty' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="paymentTotal">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'invoices.table.paymentTotal' | transloco }}
                </th>
                <td mat-cell *matCellDef="let invoice" class="app-invoices-page__cell--wrap">
                  @if (invoice.paymentTotalAmount !== null) {
                    {{
                      invoice.paymentTotalAmount
                        | localizedNumber: moneyOptions(invoice.currency)
                    }}
                  } @else {
                    {{ 'invoices.values.empty' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="actions">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'invoices.table.actions' | transloco }}
                </th>
                <td mat-cell *matCellDef="let invoice">
                  <a
                    mat-button
                    [routerLink]="detailUrl(invoice.id)"
                    [attr.aria-label]="
                      'invoices.actions.detailAria' | transloco: { number: invoiceLabel(invoice) }
                    "
                  >
                    {{ 'invoices.actions.detail' | transloco }}
                  </a>
                </td>
              </ng-container>
              <tr mat-header-row *matHeaderRowDef="displayedColumns"></tr>
              <tr mat-row *matRowDef="let invoice; columns: displayedColumns"></tr>
            </table>
          </div>
        } @else {
          <ul
            class="app-invoices-page__cards"
            [attr.aria-label]="'invoices.cards.label' | transloco"
          >
            @for (invoice of rows(); track invoice.id) {
              <li class="app-invoices-page__card">
                <dl class="app-invoices-page__card-list">
                  <div class="app-invoices-page__card-item">
                    <dt>{{ 'invoices.table.number' | transloco }}</dt>
                    <dd>{{ invoiceLabel(invoice) }}</dd>
                  </div>
                  <div class="app-invoices-page__card-item">
                    <dt>{{ 'invoices.table.supplier' | transloco }}</dt>
                    <dd>{{ supplierKey(invoice.supplierCode) | transloco }}</dd>
                  </div>
                  <div class="app-invoices-page__card-item">
                    <dt>{{ 'invoices.table.type' | transloco }}</dt>
                    <dd>{{ typeKey(invoice.invoiceType) | transloco }}</dd>
                  </div>
                  <div class="app-invoices-page__card-item">
                    <dt>{{ 'invoices.table.issueDate' | transloco }}</dt>
                    <dd>
                      @if (invoice.issueDate) {
                        {{ invoice.issueDate | localizedDate }}
                      } @else {
                        {{ 'invoices.values.empty' | transloco }}
                      }
                    </dd>
                  </div>
                  <div class="app-invoices-page__card-item">
                    <dt>{{ 'invoices.table.billingPeriod' | transloco }}</dt>
                    <dd>
                      @if (invoice.billingPeriodStart || invoice.billingPeriodEnd) {
                        {{ invoice.billingPeriodStart | localizedDate }} –
                        {{ invoice.billingPeriodEnd | localizedDate }}
                      } @else {
                        {{ 'invoices.values.empty' | transloco }}
                      }
                    </dd>
                  </div>
                  <div class="app-invoices-page__card-item">
                    <dt>{{ 'invoices.table.total' | transloco }}</dt>
                    <dd>
                      @if (invoice.totalAmount !== null) {
                        {{
                          invoice.totalAmount | localizedNumber: moneyOptions(invoice.currency)
                        }}
                      } @else {
                        {{ 'invoices.values.empty' | transloco }}
                      }
                    </dd>
                  </div>
                  <div class="app-invoices-page__card-item">
                    <dt>{{ 'invoices.table.paymentTotal' | transloco }}</dt>
                    <dd>
                      @if (invoice.paymentTotalAmount !== null) {
                        {{
                          invoice.paymentTotalAmount
                            | localizedNumber: moneyOptions(invoice.currency)
                        }}
                      } @else {
                        {{ 'invoices.values.empty' | transloco }}
                      }
                    </dd>
                  </div>
                </dl>
                <div class="app-invoices-page__actions">
                  <a
                    mat-button
                    [routerLink]="detailUrl(invoice.id)"
                    [attr.aria-label]="
                      'invoices.actions.detailAria' | transloco: { number: invoiceLabel(invoice) }
                    "
                  >
                    {{ 'invoices.actions.detail' | transloco }}
                  </a>
                </div>
              </li>
            }
          </ul>
        }

        <mat-paginator
          class="app-invoices-page__paginator"
          [length]="totalElements()"
          [pageIndex]="pageIndex()"
          [pageSize]="pageSize()"
          [pageSizeOptions]="pageSizeOptions"
          [attr.aria-label]="'invoices.pagination.label' | transloco"
          (page)="onPage($event)"
        />
      }
    </section>
  `,
  styles: `
    .app-invoices-page {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }

    .app-invoices-page__filters {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      gap: 0.75rem;
      margin-bottom: 0.75rem;
      min-width: 0;
    }

    .app-invoices-page__filter-field {
      display: flex;
      flex: 1 1 12rem;
      flex-direction: column;
      min-width: 0;
    }

    .app-invoices-page__filter-error {
      margin: 0.25rem 0 0;
      color: var(--mat-sys-error);
      font-size: 0.75rem;
      overflow-wrap: anywhere;
    }

    .app-invoices-page__filter-error--range {
      flex-basis: 100%;
    }

    .app-invoices-page__filter-actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem;
      align-items: center;
      min-height: 3.5rem;
    }

    .app-invoices-page__table-wrapper {
      min-width: 0;
      overflow-x: auto;
    }

    .app-invoices-page__table {
      width: 100%;
    }

    .app-invoices-page__cell--wrap {
      overflow-wrap: anywhere;
    }

    .app-invoices-page__actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.25rem;
      min-width: 0;
    }

    .app-invoices-page__cards {
      display: grid;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-invoices-page__card {
      min-width: 0;
      padding: 0.75rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
    }

    .app-invoices-page__card-list {
      display: grid;
      gap: 0.5rem;
      margin: 0;
    }

    .app-invoices-page__card-item {
      min-width: 0;
    }

    .app-invoices-page__card-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-invoices-page__card-item dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-invoices-page__paginator {
      margin-top: 0.75rem;
      overflow-x: auto;
    }
  `,
})
export class InvoicesPageComponent implements OnInit {
  private readonly api = inject(InvoicesApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly viewport = inject(ViewportService);
  protected readonly displayedColumns = DISPLAYED_COLUMNS;
  protected readonly pageSizeOptions = INVOICE_PAGE_SIZE_OPTIONS;
  protected readonly suppliers = INVOICE_SUPPLIERS;
  protected readonly maxInvoiceNumberLength = INVOICE_NUMBER_MAX_LENGTH;
  protected readonly maxDocumentNumberLength = INVOICE_DOCUMENT_NUMBER_MAX_LENGTH;
  protected readonly supplierKey = invoiceSupplierKey;
  protected readonly typeKey = invoiceTypeKey;

  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly rows = signal<readonly InvoiceSummary[]>([]);
  protected readonly totalElements = signal(0);
  protected readonly pageIndex = signal(0);
  protected readonly pageSize = signal<number>(DEFAULT_INVOICE_PAGE_SIZE);
  protected readonly appliedFilters = signal<InvoiceListFilters>(EMPTY_FILTERS);
  protected readonly submitted = signal(false);

  protected readonly form: InvoicesFiltersForm = new FormGroup(
    {
      supplier: new FormControl<string | null>(null),
      invoiceNumber: new FormControl<string>('', {
        nonNullable: true,
        validators: [Validators.maxLength(INVOICE_NUMBER_MAX_LENGTH)],
      }),
      documentNumber: new FormControl<string>('', {
        nonNullable: true,
        validators: [Validators.maxLength(INVOICE_DOCUMENT_NUMBER_MAX_LENGTH)],
      }),
      from: new FormControl<string>('', { nonNullable: true }),
      to: new FormControl<string>('', { nonNullable: true }),
    },
    { validators: rangeValidator },
  );

  protected readonly hasActiveFilters = computed(() => {
    const filters = this.appliedFilters();
    return (
      filters.supplier !== null ||
      filters.invoiceNumber !== null ||
      filters.documentNumber !== null ||
      filters.from !== null ||
      filters.to !== null
    );
  });

  ngOnInit(): void {
    this.loadInvoices();
  }

  protected loadInvoices(): void {
    this.loading.set(true);
    this.errorKey.set(null);
    const filters = this.appliedFilters();
    this.api
      .list({
        page: this.pageIndex(),
        size: this.pageSize(),
        supplier: filters.supplier,
        invoiceNumber: filters.invoiceNumber,
        documentNumber: filters.documentNumber,
        from: filters.from,
        to: filters.to,
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          const page = normalizeInvoicePage(response);
          this.rows.set(page.content);
          this.totalElements.set(page.totalElements);
          this.loading.set(false);
        },
        error: () => {
          this.rows.set([]);
          this.totalElements.set(0);
          this.errorKey.set('invoices.states.loadError');
          this.loading.set(false);
        },
      });
  }

  protected submitFilters(): void {
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const value = this.form.getRawValue();
    this.appliedFilters.set({
      supplier: normalizeText(value.supplier ?? ''),
      invoiceNumber: normalizeText(value.invoiceNumber),
      documentNumber: normalizeText(value.documentNumber),
      from: normalizeText(value.from),
      to: normalizeText(value.to),
    });
    this.pageIndex.set(0);
    this.loadInvoices();
  }

  protected clearFilters(): void {
    this.form.reset({ supplier: null, invoiceNumber: '', documentNumber: '', from: '', to: '' });
    this.submitted.set(false);
    this.appliedFilters.set(EMPTY_FILTERS);
    this.pageIndex.set(0);
    this.loadInvoices();
  }

  protected onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.loadInvoices();
  }

  protected invoiceLabel(invoice: InvoiceSummary): string {
    if (invoice.documentNumber !== null) {
      return invoice.documentNumber;
    }
    return invoice.invoiceNumber.length > 0 ? invoice.invoiceNumber : `#${invoice.id}`;
  }

  protected detailUrl(id: number): string {
    return invoiceDetailUrl(id);
  }

  protected moneyOptions(currency: string | null): Intl.NumberFormatOptions {
    return { style: 'currency', currency: invoiceCurrency(currency) };
  }
}
