import { HttpContext } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable, of, switchMap } from 'rxjs';

import type { CreateGroupRequest } from '../../core/api/generated/models/create-group-request';
import type { GroupResponse } from '../../core/api/generated/models/group-response';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { GroupUserPageResponse } from '../../core/api/generated/models/group-user-page-response';
import type { MoveGroupRequest } from '../../core/api/generated/models/move-group-request';
import type { UpdateGroupRequest } from '../../core/api/generated/models/update-group-request';
import { GroupsService } from '../../core/api/generated/services/groups.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';

@Injectable({ providedIn: 'root' })
export class GroupsApiService {
  private readonly groupsService = inject(GroupsService);
  private readonly csrfToken = inject(CsrfTokenService);

  tree(context?: HttpContext): Observable<GroupTreeNodeResponse[]> {
    return this.groupsService.tree({}, context);
  }

  create(body: CreateGroupRequest, context?: HttpContext): Observable<GroupResponse> {
    return this.withCsrf((token) =>
      this.groupsService.create2({ 'X-XSRF-TOKEN': token, body }, context),
    );
  }

  update(
    id: number,
    body: UpdateGroupRequest,
    context?: HttpContext,
  ): Observable<GroupResponse> {
    return this.withCsrf((token) =>
      this.groupsService.update3({ id, 'X-XSRF-TOKEN': token, body }, context),
    );
  }

  move(id: number, body: MoveGroupRequest, context?: HttpContext): Observable<GroupResponse> {
    return this.withCsrf((token) =>
      this.groupsService.move({ id, 'X-XSRF-TOKEN': token, body }, context),
    );
  }

  remove(id: number, context?: HttpContext): Observable<void> {
    return this.withCsrf((token) =>
      this.groupsService.delete2({ id, 'X-XSRF-TOKEN': token }, context),
    );
  }

  users(
    id: number,
    page: number,
    size: number,
    context?: HttpContext,
  ): Observable<GroupUserPageResponse> {
    return this.groupsService.users({ id, page, size }, context);
  }

  getVersion(id: number, context?: HttpContext): Observable<number> {
    return this.groupsService.get3({ id }, context).pipe(
      map((group) => {
        const version = group.version;
        if (typeof version !== 'number' || !Number.isInteger(version) || version < 0) {
          throw new Error('Group response is missing a valid version');
        }
        return version;
      }),
    );
  }

  private withCsrf<T>(request: (token: string) => Observable<T>): Observable<T> {
    return this.resolveCsrfToken().pipe(switchMap((token) => request(token)));
  }

  private resolveCsrfToken(): Observable<string> {
    const token = this.csrfToken.getToken();
    if (token !== null) {
      return of(token);
    }
    return this.csrfToken.refresh().pipe(map(() => this.csrfToken.getToken() ?? ''));
  }
}
