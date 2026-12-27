import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  input,
  linkedSignal,
  signal,
  effect,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatPaginatorModule, type PageEvent } from '@angular/material/paginator';
import { MatTableModule } from '@angular/material/table';
import { TranslocoPipe } from '@jsverse/transloco';
import { type Subscription } from 'rxjs';

import type { GroupUserResponse } from '../../core/api/generated/models/group-user-response';
import { ViewportService } from '../../core/layout/viewport.service';
import { EmptyStateComponent } from '../../shared/ui/states/empty-state.component';
import { ErrorStateComponent } from '../../shared/ui/states/error-state.component';
import { LoadingStateComponent } from '../../shared/ui/states/loading-state.component';
import { GroupsApiService } from './groups-api.service';

const KNOWN_USER_STATUSES = new Set(['PENDING', 'APPROVED', 'REJECTED', 'DISABLED']);
const DEFAULT_PAGE_SIZE = 20;

@Component({
  selector: 'app-group-users',
  imports: [
    EmptyStateComponent,
    ErrorStateComponent,
    LoadingStateComponent,
    MatPaginatorModule,
    MatTableModule,
    TranslocoPipe,
  ],
  template: `
    <section class="app-group-users" [attr.aria-label]="'groups.users.title' | transloco">
      <h2 class="app-group-users__title">{{ 'groups.users.title' | transloco }}</h2>

      @if (loading()) {
        <app-loading-state />
      } @else if (errorKey(); as error) {
        <app-error-state [messageKey]="error" (retry)="retry()" />
      } @else if (rows().length === 0) {
        <app-empty-state messageKey="groups.users.empty" />
      } @else {
        @if (viewport.isDesktop()) {
          <div class="app-group-users__table-wrapper">
            <table
              mat-table
              class="app-group-users__table"
              [dataSource]="rows()"
              [attr.aria-label]="'groups.users.label' | transloco"
            >
              <ng-container matColumnDef="email">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'groups.users.email' | transloco }}
                </th>
                <td mat-cell *matCellDef="let row">{{ row.email ?? '' }}</td>
              </ng-container>
              <ng-container matColumnDef="name">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'groups.users.name' | transloco }}
                </th>
                <td mat-cell *matCellDef="let row">{{ fullName(row) }}</td>
              </ng-container>
              <ng-container matColumnDef="status">
                <th mat-header-cell *matHeaderCellDef scope="col">
                  {{ 'groups.users.status' | transloco }}
                </th>
                <td mat-cell *matCellDef="let row">{{ statusKey(row.status) | transloco }}</td>
              </ng-container>
              <tr mat-header-row *matHeaderRowDef="displayedColumns"></tr>
              <tr mat-row *matRowDef="let row; columns: displayedColumns"></tr>
            </table>
          </div>
        } @else {
          <ul class="app-group-users__cards">
            @for (user of rows(); track user.id ?? $index) {
              <li class="app-group-users__card">
                <dl class="app-group-users__card-list">
                  <div class="app-group-users__card-item">
                    <dt>{{ 'groups.users.email' | transloco }}</dt>
                    <dd>{{ user.email ?? '' }}</dd>
                  </div>
                  <div class="app-group-users__card-item">
                    <dt>{{ 'groups.users.name' | transloco }}</dt>
                    <dd>{{ fullName(user) }}</dd>
                  </div>
                  <div class="app-group-users__card-item">
                    <dt>{{ 'groups.users.status' | transloco }}</dt>
                    <dd>{{ statusKey(user.status) | transloco }}</dd>
                  </div>
                </dl>
              </li>
            }
          </ul>
        }

        <mat-paginator
          class="app-group-users__paginator"
          [length]="totalElements()"
          [pageIndex]="pageIndex()"
          [pageSize]="pageSize()"
          [pageSizeOptions]="pageSizeOptions"
          [attr.aria-label]="'groups.users.label' | transloco"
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

    .app-group-users {
      min-width: 0;
      margin-top: 1rem;
      padding: 1rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface-container-low);
    }

    .app-group-users__title {
      margin: 0 0 0.75rem;
      font-size: 1.125rem;
      font-weight: 600;
    }

    .app-group-users__table-wrapper {
      max-width: 100%;
      overflow-x: auto;
    }

    .app-group-users__table {
      width: 100%;
    }

    .app-group-users__cards {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .app-group-users__card {
      min-width: 0;
      padding: 0.75rem 1rem;
      border: 1px solid var(--mat-sys-outline-variant);
      border-radius: 0.5rem;
      background-color: var(--mat-sys-surface);
    }

    .app-group-users__card-list {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      margin: 0;
    }

    .app-group-users__card-item {
      min-width: 0;
    }

    .app-group-users__card-item dt {
      font-size: 0.75rem;
      font-weight: 600;
      opacity: 0.75;
    }

    .app-group-users__card-item dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .app-group-users__paginator {
      margin-top: 0.5rem;
      max-width: 100%;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class GroupUsersComponent {
  readonly groupId = input.required<number>();

  protected readonly viewport = inject(ViewportService);
  private readonly groupsApi = inject(GroupsApiService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly displayedColumns = ['email', 'name', 'status'];
  protected readonly pageSizeOptions = [10, DEFAULT_PAGE_SIZE, 50];

  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly rows = signal<readonly GroupUserResponse[]>([]);
  protected readonly totalElements = signal(0);
  protected readonly pageSize = signal(DEFAULT_PAGE_SIZE);
  protected readonly pageIndex = linkedSignal<number, number>({
    source: () => this.groupId(),
    computation: () => 0,
  });
  private readonly reloadTrigger = signal(0);

  constructor() {
    effect((onCleanup) => {
      const groupId = this.groupId();
      const page = this.pageIndex();
      const size = this.pageSize();
      this.reloadTrigger();
      const subscription = this.loadUsers(groupId, page, size);
      onCleanup(() => subscription.unsubscribe());
    });
  }

  protected retry(): void {
    this.reloadTrigger.update((value) => value + 1);
  }

  protected onPage(event: PageEvent): void {
    this.pageSize.set(event.pageSize);
    this.pageIndex.set(event.pageIndex);
  }

  protected fullName(user: GroupUserResponse): string {
    const parts = [user.firstName, user.lastName]
      .filter((part): part is string => typeof part === 'string' && part.trim().length > 0)
      .map((part) => part.trim());
    return parts.join(' ');
  }

  protected statusKey(status: string | undefined): string {
    const normalized = typeof status === 'string' ? status.toUpperCase() : '';
    return `groups.users.states.${KNOWN_USER_STATUSES.has(normalized) ? normalized : 'UNKNOWN'}`;
  }

  private loadUsers(groupId: number, page: number, size: number): Subscription {
    this.loading.set(true);
    this.errorKey.set(null);
    return this.groupsApi
      .users(groupId, page, size)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          this.rows.set(response.content ?? []);
          this.totalElements.set(response.totalElements ?? 0);
          this.loading.set(false);
        },
        error: () => {
          this.rows.set([]);
          this.totalElements.set(0);
          this.errorKey.set('groups.users.loadError');
          this.loading.set(false);
        },
      });
  }
}
