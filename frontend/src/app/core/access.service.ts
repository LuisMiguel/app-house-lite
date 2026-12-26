import { computed, inject, Injectable, signal } from '@angular/core';
import { finalize, map, Observable, tap } from 'rxjs';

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

  load(): Observable<void> {
    this.loadingState.set(true);
    this.errorState.set(null);
    return this.usersService.modules().pipe(
      tap({
        next: (modules) => this.modulesState.set(modules),
        error: (error: unknown) => this.errorState.set(error),
      }),
      finalize(() => this.loadingState.set(false)),
      map(() => undefined),
    );
  }

  reload(): Observable<void> {
    return this.load();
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
}
