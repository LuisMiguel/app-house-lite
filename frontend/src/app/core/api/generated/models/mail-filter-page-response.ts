/* tslint:disable */
/* eslint-disable */
import { MailFilterResponse } from '../models/mail-filter-response';
export interface MailFilterPageResponse {
  content?: Array<MailFilterResponse>;
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}
