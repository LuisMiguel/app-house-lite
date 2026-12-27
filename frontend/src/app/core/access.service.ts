import { computed, inject, Injectable, signal } from '@angular/core';
import { finalize, map, Observable, of, shareReplay, tap } from 'rxjs';

import { UsersService } from './api/generated/services/users.service';
import type { MeModuleResponse } from './api/generated/models';

export type ModuleRole = 'READER' | 'ADMIN';
export type EffectiveModuleRole = ModuleRole | 'NO_ACCESS';

function isModuleRole(role: unknown): role is ModuleRole {
  return role === 'READER' || role === 'ADMIN';
}

@Injectable({ providedIn: 'root' })
export class AccessService {
  private readonly usersService = inject(UsersService);
  private readonly modulesState = signal<readonly MeModuleResponse[]>([]);
  private readonly loadingState = signal(false);
  private readonly errorState = signal<unknown>(null);

  private loadInFlight$: Observable<void> | null = null;
  private loaded = false;
  private loadGeneration = 0;

  readonly loading = this.loadingState.asReadonly();
  readonly error = this.errorState.asReadonly();
  readonly roles = computed<ReadonlyMap<string, ModuleRole>>(() => {
    const roles = new Map<string, ModuleRole>();
    for (const module of this.modulesState()) {
      if (module.active !== true) {
        continue;
      }
      const code = module.code;
      const role = module.role;
      if (typeof code !== 'string' || code.length === 0 || !isModuleRole(role)) {
        continue;
      }
      roles.set(code, role);
    }
    return roles;
  });

  ensureLoaded(): Observable<void> {
    if (this.loaded) {
      return of(undefined);
    }
    if (this.loadInFlight$ !== null) {
      return this.loadInFlight$;
    }
    return this.startLoad();
  }

  reload(): Observable<void> {
    return this.startLoad();
  }

  reset(): void {
    this.loadGeneration += 1;
    this.loadInFlight$ = null;
    this.loaded = false;
    this.modulesState.set([]);
    this.errorState.set(null);
    this.loadingState.set(false);
  }

  role(code: string): EffectiveModuleRole {
    return this.roles().get(code) ?? 'NO_ACCESS';
  }

  canRead(code: string): boolean {
    const role = this.roles().get(code);
    return role === 'READER' || role === 'ADMIN';
  }

  canWrite(code: string): boolean {
    return this.roles().get(code) === 'ADMIN';
  }

  private startLoad(): Observable<void> {
    const generation = ++this.loadGeneration;
    this.loadingState.set(true);
    this.errorState.set(null);
    const request$ = this.usersService.modules().pipe(
      tap({
        next: (modules) => {
          this.whenCurrent(generation, () => {
            this.modulesState.set(modules);
            this.loaded = true;
          });
        },
        error: (error: unknown) => {
          this.whenCurrent(generation, () => this.errorState.set(error));
        },
      }),
      finalize(() => {
        this.whenCurrent(generation, () => {
          this.loadingState.set(false);
          this.loadInFlight$ = null;
        });
      }),
      map(() => undefined),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    this.loadInFlight$ = request$;
    return request$;
  }

  private whenCurrent(generation: number, action: () => void): void {
    if (generation !== this.loadGeneration) {
      return;
    }
    action();
  }
}
