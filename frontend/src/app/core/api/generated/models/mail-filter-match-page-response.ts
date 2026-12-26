/* tslint:disable */
/* eslint-disable */
import { MailFilterMatchMessageResponse } from '../models/mail-filter-match-message-response';
export interface MailFilterMatchPageResponse {
  content?: Array<MailFilterMatchMessageResponse>;
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}
