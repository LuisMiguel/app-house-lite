import { HttpContext } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable, of, switchMap } from 'rxjs';

import type { ApproveUserRequest } from '../../core/api/generated/models/approve-user-request';
import type { GroupTreeNodeResponse } from '../../core/api/generated/models/group-tree-node-response';
import type { UpdateUserGroupRequest } from '../../core/api/generated/models/update-user-group-request';
import type { UpdateUserModuleRoleRequest } from '../../core/api/generated/models/update-user-module-role-request';
import type { UpdateUserRequest } from '../../core/api/generated/models/update-user-request';
import type { UserDetailResponse } from '../../core/api/generated/models/user-detail-response';
import type { UserPageResponse } from '../../core/api/generated/models/user-page-response';
import { GroupsService } from '../../core/api/generated/services/groups.service';
import { UsersService } from '../../core/api/generated/services/users.service';
import { CsrfTokenService } from '../../core/csrf/csrf-token.service';
import type { UserModuleRole, UserStatus } from './user-access';

@Injectable({ providedIn: 'root' })
export class UsersApiService {
  private readonly usersService = inject(UsersService);
  private readonly groupsService = inject(GroupsService);
  private readonly csrfToken = inject(CsrfTokenService);

  list(
    status: UserStatus | null = null,
    groupId: number | null = null,
    page = 0,
    size = 20,
    context?: HttpContext,
  ): Observable<UserPageResponse> {
    return this.usersService.list3(
      {
        ...(status !== null ? { status } : {}),
        ...(groupId !== null ? { groupId } : {}),
        page,
        size,
      },
      context,
    );
  }

  pendingCount(context?: HttpContext): Observable<number> {
    return this.usersService.pendingCount({}, context).pipe(
      map((response) => {
        const count = response.count;
        return typeof count === 'number' && Number.isFinite(count) && count >= 0 ? count : 0;
      }),
    );
  }

  detail(id: number, context?: HttpContext): Observable<UserDetailResponse> {
    return this.usersService.get4({ id }, context);
  }

  update(
    id: number,
    body: UpdateUserRequest,
    context?: HttpContext,
  ): Observable<UserDetailResponse> {
    return this.withCsrf((token) =>
      this.usersService.update4({ id, 'X-XSRF-TOKEN': token, body }, context),
    );
  }

  changeGroup(
    id: number,
    body: UpdateUserGroupRequest,
    context?: HttpContext,
  ): Observable<UserDetailResponse> {
    return this.withCsrf((token) =>
      this.usersService.changeGroup({ id, 'X-XSRF-TOKEN': token, body }, context),
    );
  }

  changeModuleRole(
    id: number,
    moduleCode: string,
    role: UserModuleRole,
    context?: HttpContext,
  ): Observable<UserDetailResponse> {
    const body: UpdateUserModuleRoleRequest = { role };
    return this.withCsrf((token) =>
      this.usersService.changeModuleRole(
        { id, moduleCode, 'X-XSRF-TOKEN': token, body },
        context,
      ),
    );
  }

  approve(
    id: number,
    body: ApproveUserRequest,
    context?: HttpContext,
  ): Observable<UserDetailResponse> {
    return this.withCsrf((token) =>
      this.usersService.approve({ id, 'X-XSRF-TOKEN': token, body }, context),
    );
  }

  reject(id: number, context?: HttpContext): Observable<UserDetailResponse> {
    return this.withCsrf((token) =>
      this.usersService.reject({ id, 'X-XSRF-TOKEN': token }, context),
    );
  }

  reopen(id: number, context?: HttpContext): Observable<UserDetailResponse> {
    return this.withCsrf((token) =>
      this.usersService.reopen({ id, 'X-XSRF-TOKEN': token }, context),
    );
  }

  disable(id: number, context?: HttpContext): Observable<UserDetailResponse> {
    return this.withCsrf((token) =>
      this.usersService.disable({ id, 'X-XSRF-TOKEN': token }, context),
    );
  }

  enable(id: number, context?: HttpContext): Observable<UserDetailResponse> {
    return this.withCsrf((token) =>
      this.usersService.enable({ id, 'X-XSRF-TOKEN': token }, context),
    );
  }

  visibleGroups(context?: HttpContext): Observable<GroupTreeNodeResponse[]> {
    return this.groupsService.tree({}, context);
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
