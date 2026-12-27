import { HttpContext } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable, of, switchMap } from 'rxjs';

import type { ModuleResponse } from '../../core/api/generated/models/module-response';
import type { UpdateModuleRequest } from '../../core/api/generated/models/update-module-request';
import { ModulesService } from '../../core/api/generated/services/modules.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';

@Injectable({ providedIn: 'root' })
export class ModulesApiService {
  private readonly modulesService = inject(ModulesService);
  private readonly csrfToken = inject(CsrfTokenService);

  list(context?: HttpContext): Observable<ModuleResponse[]> {
    return this.modulesService.list4({}, context);
  }

  get(code: string, context?: HttpContext): Observable<ModuleResponse> {
    return this.modulesService.get({ code }, context);
  }

  update(
    code: string,
    body: UpdateModuleRequest,
    context?: HttpContext,
  ): Observable<ModuleResponse> {
    return this.resolveCsrfToken().pipe(
      switchMap((token) =>
        this.modulesService.update(
          { code, 'X-XSRF-TOKEN': token, body },
          context,
        ),
      ),
    );
  }

  private resolveCsrfToken(): Observable<string> {
    const token = this.csrfToken.getToken();
    if (token !== null) {
      return of(token);
    }
    return this.csrfToken.refresh().pipe(map(() => this.csrfToken.getToken() ?? ''));
  }
}
