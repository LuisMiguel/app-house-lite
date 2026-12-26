/* tslint:disable */
/* eslint-disable */
import { AccessLogResponse } from '../models/access-log-response';
export interface AccessLogPageResponse {
  content?: Array<AccessLogResponse>;
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}
