/* tslint:disable */
/* eslint-disable */
import { MailFilterRunResponse } from '../models/mail-filter-run-response';
export interface MailFilterRunPageResponse {
  content?: Array<MailFilterRunResponse>;
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}
