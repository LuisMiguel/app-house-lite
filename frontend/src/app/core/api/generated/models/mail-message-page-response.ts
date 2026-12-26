/* tslint:disable */
/* eslint-disable */
import { MailMessageResponse } from '../models/mail-message-response';
export interface MailMessagePageResponse {
  content?: Array<MailMessageResponse>;
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}
