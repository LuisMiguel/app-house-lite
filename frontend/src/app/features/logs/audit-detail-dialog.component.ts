import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { TranslocoPipe } from '@jsverse/transloco';

import type { AuditLogResponse } from '../../core/api/generated/models/audit-log-response';
import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { ViewportService } from '../../core/layout/viewport.service';
import {
  auditActionKey,
  entityTypeKey,
} from './audit-catalog';
import { auditChangeKey, buildAuditDiff } from './audit-diff';

const DATE_TIME_FORMAT: Intl.DateTimeFormatOptions = {
  dateStyle: 'medium',
  timeStyle: 'medium',
};

@Component({
  selector: 'app-audit-detail-dialog',
  imports: [LocalizedDatePipe, MatButtonModule, MatDialogModule, TranslocoPipe],
  template: `
    <h2 mat-dialog-title>{{ 'logs.detail.title' | transloco }}</h2>
    <mat-dialog-content class="app-audit-detail-dialog" tabindex="0">
      <dl class="app-audit-detail-dialog__meta">
        <div class="app-audit-detail-dialog__meta-item">
          <dt>{{ 'logs.detail.occurredAt' | transloco }}</dt>
          <dd>
            @if (entry.occurredAt) {
              {{ entry.occurredAt | localizedDate: dateTimeFormat }}
            } @else {
              {{ 'logs.values.empty' | transloco }}
            }
          </dd>
        </div>
        <div class="app-audit-detail-dialog__meta-item">
          <dt>{{ 'logs.detail.actor' | transloco }}</dt>
          <dd>
            @if (entry.actorId !== undefined && entry.actorId !== null) {
              {{ entry.actorId }}
            } @else {
              {{ 'logs.values.empty' | transloco }}
            }
          </dd>
        </div>
        <div class="app-audit-detail-dialog__meta-item">
          <dt>{{ 'logs.detail.action' | transloco }}</dt>
          <dd>
            @if (actionKey(entry.action); as key) {
              {{ key | transloco }}
            } @else if (entry.action) {
              <span class="app-audit-detail-dialog__unknown-action">{{ entry.action }}</span>
            } @else {
              {{ 'logs.values.empty' | transloco }}
            }
          </dd>
        </div>
        <div class="app-audit-detail-dialog__meta-item">
          <dt>{{ 'logs.detail.entityType' | transloco }}</dt>
          <dd>
            @if (entityKey(entry.entityType); as key) {
              {{ key | transloco }}
            } @else if (entry.entityType) {
              <span class="app-audit-detail-dialog__unknown-action">{{ entry.entityType }}</span>
            } @else {
              {{ 'logs.values.empty' | transloco }}
            }
          </dd>
        </div>
        <div class="app-audit-detail-dialog__meta-item">
          <dt>{{ 'logs.detail.entityId' | transloco }}</dt>
          <dd>
            @if (entry.entityId !== undefined && entry.entityId !== null) {
              {{ entry.entityId }}
            } @else {
              {{ 'logs.values.empty' | transloco }}
            }
          </dd>
        </div>
      </dl>

      <section
        class="app-audit-detail-dialog__values"
        [attr.aria-label]="'logs.detail.valuesTitle' | transloco"
      >
        <h3 class="app-audit-detail-dialog__title">
          {{ 'logs.detail.valuesTitle' | transloco }}
        </h3>

        @if (rows().length === 0) {
          <p class="app-audit-detail-dialog__empty">{{ 'logs.detail.noValues' | transloco }}</p>
        } @else if (viewport.isDesktop()) {
          <div class="app-audit-detail-dialog__table-wrapper">
            <table
              class="app-audit-detail-dialog__table"
              [attr.aria-label]="'logs.detail.tableLabel' | transloco"
            >
              <thead>
                <tr>
                  <th scope="col">{{ 'logs.detail.field' | transloco }}</th>
                  <th scope="col">{{ 'logs.detail.previous' | transloco }}</th>
                  <th scope="col">{{ 'logs.detail.next' | transloco }}</th>
                </tr>
              </thead>
              <tbody>
                @for (row of rows(); track row.field) {
                  <tr [class.app-audit-detail-dialog__row--changed]="row.change !== 'unchanged'">
                    <th scope="row" class="app-audit-detail-dialog__field-cell">
                      <span class="app-audit-detail-dialog__field">{{ row.field }}</span>
                      @if (row.change !== 'unchanged') {
                        <span
                          class="app-audit-detail-dialog__change"
                          [attr.aria-label]="
                            ('logs.detail.change' | transloco) +
                            ': ' +
                            (changeKey(row.change) | transloco)
                          "
                        >
                          {{ changeKey(row.change) | transloco }}
                        </span>
                      }
                    </th>
                    <td>
                      @if (row.previous.length > 0) {
                        <pre class="app-audit-detail-dialog__value">{{ row.previous }}</pre>
                      } @else {
                        {{ 'logs.values.empty' | transloco }}
                      }
                    </td>
                    <td>
                      @if (row.next.length > 0) {
                        <pre class="app-audit-detail-dialog__value">{{ row.next }}</pre>
                      } @else {
                        {{ 'logs.values.empty' | transloco }}
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <ul
            class="app-audit-detail-dialog__blocks"
            [attr.aria-label]="'logs.detail.tableLabel' | transloco"
          >
            @for (row of rows(); track row.field) {
              <li
                class="app-audit-detail-dialog__block"
                [class.app-audit-detail-dialog__block--changed]="row.change !== 'unchanged'"
              >
                <div class="app-audit-detail-dialog__block-header">
                  <span class="app-audit-detail-dialog__field">{{ row.field }}</span>
                  @if (row.change !== 'unchanged') {
                    <span
                      class="app-audit-detail-dialog__change"
                      [attr.aria-label]="
                        ('logs.detail.change' | transloco) +
                        ': ' +
                        (changeKey(row.change) | transloco)
                      "
                    >
                      {{ changeKey(row.change) | transloco }}
                    </span>
                  }
                </div>
                <dl class="app-audit-detail-dialog__block-values">
                  <div class="app-audit-detail-dialog__block-value">
                    <dt>{{ 'logs.detail.previous' | transloco }}</dt>
                    <dd>
                      @if (row.previous.length > 0) {
                        <pre class="app-audit-detail-dialog__value">{{ row.previous }}</pre>
                      } @else {
                        {{ 'logs.values.empty' | transloco }}
                      }
                    </dd>
                  </div>
                  <div class="app-audit-detail-dialog__block-value">
                    <dt>{{ 'logs.detail.next' | transloco }}</dt>
                    <dd>
                      @if (row.next.length > 0) {
                        <pre class="app-audit-detail-dialog__value">{{ row.next }}</pre>
                      } @else {
                        {{ 'logs.values.empty' | transloco }}
                      }
                    </dd>
                  </div>
                </dl>
              </li>
            }
          </ul>
        }
      </section>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>
        {{ 'logs.detail.close' | transloco }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .app-audit-detail-dialog {
      min-width: 0;
    }

    .app-audit-detail-dialog__meta {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem 1.5rem;
      margin: 0 0 1rem;
    }

    .app-audit-detail-dialog__meta-item {
      min-width: 0;
    }

    .app-audit-detail-dialog__meta-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-audit-detail-dialog__meta-item dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-audit-detail-dialog__title {
      margin: 0 0 0.5rem;
      font-size: 1rem;
      font-weight: 600;
    }

    .app-audit-detail-dialog__unknown-action {
      font-family: monospace;
      overflow-wrap: anywhere;
    }

    .app-audit-detail-dialog__table-wrapper {
      max-width: 100%;
      overflow-x: auto;
    }

    .app-audit-detail-dialog__table {
      width: 100%;
      border-collapse: collapse;
    }

    .app-audit-detail-dialog__table th,
    .app-audit-detail-dialog__table td {
      padding: 0.5rem;
      text-align: left;
      vertical-align: top;
      border-bottom: 1px solid var(--mat-sys-outline-variant);
    }

    .app-audit-detail-dialog__row--changed {
      background-color: var(--mat-sys-surface-container-high);
    }

    .app-audit-detail-dialog__field-cell {
      min-width: 8rem;
    }

    .app-audit-detail-dialog__field {
      display: inline-block;
      max-width: 100%;
      font-weight: 600;
      overflow-wrap: anywhere;
    }

    .app-audit-detail-dialog__change {
      display: inline-block;
      margin-left: 0.25rem;
      padding: 0.125rem 0.375rem;
      border: 1px solid var(--mat-sys-outline);
      border-radius: 0.25rem;
      font-size: 0.75rem;
      font-weight: 600;
    }

    .app-audit-detail-dialog__value {
      max-width: 100%;
      margin: 0;
      overflow-x: auto;
      white-space: pre;
      font-family: monospace;
      font-size: 0.75rem;
    }

    .app-audit-detail-dialog__blocks {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-audit-detail-dialog__block {
      min-width: 0;
      padding: 0.75rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
    }

    .app-audit-detail-dialog__block--changed {
      background-color: var(--mat-sys-surface-container-high);
    }

    .app-audit-detail-dialog__block-header {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.25rem;
      margin-bottom: 0.5rem;
    }

    .app-audit-detail-dialog__block-values {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      margin: 0;
    }

    .app-audit-detail-dialog__block-value {
      min-width: 0;
    }

    .app-audit-detail-dialog__block-value dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-audit-detail-dialog__block-value dd {
      margin: 0;
      min-width: 0;
    }

    .app-audit-detail-dialog__empty {
      margin: 0;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AuditDetailDialogComponent {
  protected readonly entry = inject<AuditLogResponse>(MAT_DIALOG_DATA);
  protected readonly viewport = inject(ViewportService);
  protected readonly dateTimeFormat = DATE_TIME_FORMAT;
  protected readonly changeKey = auditChangeKey;
  protected readonly rows = computed(() =>
    buildAuditDiff(this.entry.previousValue, this.entry.newValue, ''),
  );

  protected actionKey(value: string | undefined): string | null {
    return auditActionKey(value);
  }

  protected entityKey(value: string | undefined): string | null {
    return entityTypeKey(value);
  }
}
