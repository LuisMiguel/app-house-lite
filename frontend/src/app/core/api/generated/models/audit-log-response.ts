/* tslint:disable */
/* eslint-disable */
export interface AuditLogResponse {
  action?: string;
  actorId?: number;
  entityId?: number;
  entityType?: string;
  groupId?: number;
  id?: number;
  newValue?: {
[key: string]: any;
};
  occurredAt?: string;
  previousValue?: {
[key: string]: any;
};
}
