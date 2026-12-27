import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { TranslocoService } from '@jsverse/transloco';

import type { ModuleResponse } from '../../core/api/generated/models/module-response';
import {
  DataTableComponent,
  type DataTableColumn,
} from '../../shared/ui/data-table/data-table.component';
import { PageHeaderComponent } from '../../shared/ui/page-header/page-header.component';
import { ModulesApiService } from './modules-api.service';

@Component({
  selector: 'app-modules-list',
  imports: [DataTableComponent, PageHeaderComponent],
  template: `
    <section class="app-modules-list">
      <app-page-header titleKey="modules.title" subtitleKey="modules.subtitle" />
      <app-data-table
        [columns]="columns()"
        [rows]="rows()"
        [loading]="loading()"
        [errorKey]="errorKey()"
        emptyKey="modules.list.empty"
        labelKey="modules.title"
        actionLabelKey="modules.list.open"
        (retry)="load()"
        (rowAction)="onRowAction($event)"
      />
    </section>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ModulesListPageComponent {
  private readonly modulesApi = inject(ModulesApiService);
  private readonly router = inject(Router);
  private readonly transloco = inject(TranslocoService);
  private readonly destroyRef = inject(DestroyRef);

  private readonly language = toSignal(this.transloco.langChanges$, {
    initialValue: this.transloco.getActiveLang(),
  });

  protected readonly loading = signal(true);
  protected readonly errorKey = signal<string | null>(null);
  protected readonly rows = signal<readonly ModuleResponse[]>([]);

  protected readonly columns = computed<readonly DataTableColumn[]>(() => {
    const language = this.language();
    return [
      { key: 'code', headerKey: 'modules.list.columns.code' },
      { key: 'name', headerKey: 'modules.list.columns.name' },
      { key: 'description', headerKey: 'modules.list.columns.description' },
      {
        key: 'active',
        headerKey: 'modules.list.columns.active',
        formatter: (value) =>
          this.transloco.translate(
            value === true ? 'modules.status.active' : 'modules.status.inactive',
            {},
            language,
          ),
      },
    ];
  });

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.errorKey.set(null);
    this.modulesApi
      .list()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (modules) => {
          this.rows.set(modules);
          this.loading.set(false);
        },
        error: () => {
          this.rows.set([]);
          this.errorKey.set('modules.errors.load');
          this.loading.set(false);
        },
      });
  }

  protected onRowAction(row: object): void {
    const code = (row as { code?: unknown }).code;
    if (typeof code !== 'string' || code.trim().length === 0) {
      return;
    }
    void this.router.navigate(['/mantenimiento/modulos', code]);
  }
}
