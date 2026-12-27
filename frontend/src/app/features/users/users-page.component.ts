import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatPaginatorModule, type PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { TranslocoPipe } from '@jsverse/transloco';
import { catchError, of } from 'rxjs';

import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { UserResponse } from '../../core/api/generated/models/user-response';
import { LocalizedDatePipe } from '../../core/i18n/localized-date.pipe';
import { ViewportService } from '../../core/layout/viewport.service';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import { findNode, normalizeGroupTree } from '../groups/group-tree';
import { UserGroupSelectComponent } from './user-group-select.component';
import {
  normalizeUserStatus,
  userStatusKey,
  type UserStatus,
} from './user-access';
import { UsersApiService } from './users-api.service';

const STATUS_FILTERS: readonly UserStatus[] = [
  'PENDING',
  'APPROVED',
  'REJECTED',
  'DISABLED',
];
const DISPLAYED_COLUMNS = [
  'email',
  'name',
  'group',
  'status',
  'lastAccess',
  'actions',
] as const;
const PAGE_SIZE_OPTIONS = [10, 20, 50] as const;
const DEFAULT_PAGE_SIZE = 20;

@Component({
  selector: 'app-users-page',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    LoadingStateComponent,
    LocalizedDatePipe,
    MatButtonModule,
    MatFormFieldModule,
    MatPaginatorModule,
    MatSelectModule,
    MatTableModule,
    PageHeaderComponent,
    RouterLink,
    TranslocoPipe,
    UserGroupSelectComponent,
  ],
  template: `
    <section class="app-users-page">
      <app-page-header titleKey="users.title" subtitleKey="users.subtitle" />

      <div
        class="app-users-page__filters"
        role="group"
        [attr.aria-label]="'users.filters.label' | transloco"
      >
        <mat-form-field class="app-users-page__filter" appearance="outline" subscriptSizing="dynamic">
          <mat-label>{{ 'users.filters.statusLabel' | transloco }}</mat-label>
          <mat-select
            [value]="statusFilter()"
            [attr.aria-label]="'users.filters.statusLabel' | transloco"
            (selectionChange)="onStatusChange($event.value)"
          >
            <mat-option [value]="null">{{ 'users.filters.statusAll' | transloco }}</mat-option>
            @for (status of statusFilters; track status) {
              <mat-option [value]="status">{{ statusKey(status) | transloco }}</mat-option>
            }
          </mat-select>
        </mat-form-field>

        <app-user-group-select
          class="app-users-page__filter"
          [nodes]="groups()"
          [selectedId]="groupFilter()"
          [allowEmpty]="true"
          labelKey="users.filters.groupLabel"
          ariaLabelKey="users.filters.groupAriaLabel"
          (selectionChange)="onGroupChange($event)"
        />
      </div>

      @if (loading()) {
        <app-loading-state />
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="loadUsers()" />
      } @else if (rows().length === 0) {
        <app-empty-state messageKey="users.table.empty" />
      } @else {
        @if (viewport.isDesktop()) {
          <div class="app-users-page__table-wrapper">
            <table
              mat-table
              class="app-users-page__table"
              [dataSource]="rows()"
              [attr.aria-label]="'users.table.label' | transloco"
            >
              <ng-container matColumnDef="email">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'users.table.email' | transloco }}
                </th>
                <td mat-cell *matCellDef="let row">{{ row.email ?? '' }}</td>
              </ng-container>
              <ng-container matColumnDef="name">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'users.table.name' | transloco }}
                </th>
                <td mat-cell *matCellDef="let row">{{ fullName(row) }}</td>
              </ng-container>
              <ng-container matColumnDef="group">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'users.table.group' | transloco }}
                </th>
                <td mat-cell *matCellDef="let row">
                  @if (groupName(row); as name) {
                    {{ name }}
                  } @else {
                    {{ 'users.group.none' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="status">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'users.table.status' | transloco }}
                </th>
                <td mat-cell *matCellDef="let row">{{ statusKey(row.status) | transloco }}</td>
              </ng-container>
              <ng-container matColumnDef="lastAccess">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'users.table.lastAccess' | transloco }}
                </th>
                <td mat-cell *matCellDef="let row">
                  @if (row.lastAccessAt) {
                    {{ row.lastAccessAt | localizedDate }}
                  } @else {
                    {{ 'users.lastAccess.never' | transloco }}
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="actions">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'users.table.actions' | transloco }}
                </th>
                <td mat-cell *matCellDef="let row">
                  <a
                    mat-button
                    [routerLink]="['/mantenimiento/usuarios', row.id]"
                    [attr.aria-label]="('users.table.viewDetail' | transloco) + ' ' + (row.email ?? '')"
                  >
                    {{ 'users.table.viewDetail' | transloco }}
                  </a>
                </td>
              </ng-container>
              <tr mat-header-row *matHeaderRowDef="displayedColumns"></tr>
              <tr mat-row *matRowDef="let row; columns: displayedColumns"></tr>
            </table>
          </div>
        } @else {
          <ul
            class="app-users-page__cards"
            [attr.aria-label]="'users.cards.label' | transloco"
          >
            @for (user of rows(); track user.id ?? $index) {
              <li class="app-users-page__card">
                <dl class="app-users-page__card-list">
                  <div class="app-users-page__card-item">
                    <dt>{{ 'users.table.email' | transloco }}</dt>
                    <dd>{{ user.email ?? '' }}</dd>
                  </div>
                  <div class="app-users-page__card-item">
                    <dt>{{ 'users.table.name' | transloco }}</dt>
                    <dd>{{ fullName(user) }}</dd>
                  </div>
                  <div class="app-users-page__card-item">
                    <dt>{{ 'users.table.group' | transloco }}</dt>
                    <dd>
                      @if (groupName(user); as name) {
                        {{ name }}
                      } @else {
                        {{ 'users.group.none' | transloco }}
                      }
                    </dd>
                  </div>
                  <div class="app-users-page__card-item">
                    <dt>{{ 'users.table.status' | transloco }}</dt>
                    <dd>{{ statusKey(user.status) | transloco }}</dd>
                  </div>
                  <div class="app-users-page__card-item">
                    <dt>{{ 'users.table.lastAccess' | transloco }}</dt>
                    <dd>
                      @if (user.lastAccessAt) {
                        {{ user.lastAccessAt | localizedDate }}
                      } @else {
                        {{ 'users.lastAccess.never' | transloco }}
                      }
                    </dd>
                  </div>
                </dl>
                <a
                  mat-button
                  [routerLink]="['/mantenimiento/usuarios', user.id]"
                  [attr.aria-label]="('users.cards.viewDetail' | transloco) + ' ' + (user.email ?? '')"
                >
                  {{ 'users.cards.viewDetail' | transloco }}
                </a>
              </li>
            }
          </ul>
        }

        <mat-paginator
          class="app-users-page__paginator"
          [length]="totalElements()"
          [pageIndex]="pageIndex()"
          [pageSize]="pageSize()"
          [pageSizeOptions]="pageSizeOptions"
          [attr.aria-label]="'users.pagination.label' | transloco"
          (page)="onPage($event)"
        />
      }
    </section>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
      max-width: 100%;
    }

    .app-users-page {
      min-width: 0;
    }

    .app-users-page__filters {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
      margin-bottom: 1rem;
    }

    .app-users-page__filter {
      flex: 1 1 12rem;
      min-width: 0;
    }

    .app-users-page__table-wrapper {
      max-width: 100%;
      overflow-x: auto;
    }

    .app-users-page__table {
      width: 100%;
    }

    .app-users-page__cards {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-users-page__card {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      min-width: 0;
      padding: 1rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
    }

    .app-users-page__card-list {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      margin: 0;
    }

    .app-users-page__card-item {
      min-width: 0;
    }

    .app-users-page__card-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-users-page__card-item dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-users-page__paginator {
      margin-top: 0.75rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UsersPageComponent implements OnInit {
  private readonly usersApi = inject(UsersApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly viewport = inject(ViewportService);
  protected readonly statusFilters = STATUS_FILTERS;
  protected readonly displayedColumns = DISPLAYED_COLUMNS;
  protected readonly pageSizeOptions = PAGE_SIZE_OPTIONS;
  protected readonly statusKey = userStatusKey;

  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly rows = signal<readonly UserResponse[]>([]);
  protected readonly totalElements = signal(0);
  protected readonly pageIndex = signal(0);
  protected readonly pageSize = signal(DEFAULT_PAGE_SIZE);
  protected readonly statusFilter = signal<UserStatus | null>(null);
  protected readonly groupFilter = signal<number | null>(null);
  protected readonly groups = signal<readonly GroupTreeNodeResponse[]>([]);

  private readonly groupTree = computed(() => normalizeGroupTree(this.groups()));

  ngOnInit(): void {
    this.loadGroups();
    this.loadUsers();
  }

  protected onStatusChange(value: unknown): void {
    const normalized = normalizeUserStatus(value);
    this.statusFilter.set(normalized === 'UNKNOWN' ? null : normalized);
    this.pageIndex.set(0);
    this.loadUsers();
  }

  protected onGroupChange(value: number | null): void {
    this.groupFilter.set(value);
    this.pageIndex.set(0);
    this.loadUsers();
  }

  protected onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.loadUsers();
  }

  protected loadUsers(): void {
    this.loading.set(true);
    this.errorKey.set(null);
    this.usersApi
      .list(
        this.statusFilter(),
        this.groupFilter(),
        this.pageIndex(),
        this.pageSize(),
      )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          this.rows.set((page.content ?? []).filter((user) => user !== null));
          const total = page.totalElements;
          this.totalElements.set(
            typeof total === 'number' && Number.isFinite(total) && total >= 0
              ? total
              : (page.content ?? []).length,
          );
          this.loading.set(false);
        },
        error: () => {
          this.rows.set([]);
          this.totalElements.set(0);
          this.errorKey.set('users.states.loadError');
          this.loading.set(false);
        },
      });
  }

  private loadGroups(): void {
    this.usersApi
      .visibleGroups()
      .pipe(
        catchError(() => of([])),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((groups) => {
        this.groups.set(groups ?? []);
      });
  }

  protected fullName(user: UserResponse): string {
    const firstName = typeof user.firstName === 'string' ? user.firstName : '';
    const lastName = typeof user.lastName === 'string' ? user.lastName : '';
    return `${firstName} ${lastName}`.trim();
  }

  protected groupName(user: UserResponse): string | null {
    const groupId = user.groupId;
    if (typeof groupId !== 'number' || !Number.isInteger(groupId)) {
      return null;
    }
    return findNode(this.groupTree(), groupId)?.name ?? String(groupId);
  }
}
