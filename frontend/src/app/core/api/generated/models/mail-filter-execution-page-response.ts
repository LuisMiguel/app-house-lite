/* tslint:disable */
/* eslint-disable */
import { MailFilterExecutionResponse } from '../models/mail-filter-execution-response';
export interface MailFilterExecutionPageResponse {
  content?: Array<MailFilterExecutionResponse>;
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}
