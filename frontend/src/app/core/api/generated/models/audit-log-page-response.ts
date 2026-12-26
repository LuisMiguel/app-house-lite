/* tslint:disable */
/* eslint-disable */
import { AuditLogResponse } from '../models/audit-log-response';
export interface AuditLogPageResponse {
  content?: Array<AuditLogResponse>;
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}
