/* tslint:disable */
/* eslint-disable */
import { MailAccountResponse } from '../models/mail-account-response';
export interface MailAccountPageResponse {
  content?: Array<MailAccountResponse>;
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}
