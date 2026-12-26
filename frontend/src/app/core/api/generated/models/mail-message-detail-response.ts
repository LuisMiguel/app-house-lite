/* tslint:disable */
/* eslint-disable */
import { MailMessageAttachmentResponse } from '../models/mail-message-attachment-response';
export interface MailMessageDetailResponse {
  accountId?: number;
  attachments?: Array<MailMessageAttachmentResponse>;
  hasAttachments?: boolean;
  id?: number;
  readAt?: string;
  receivedAt?: string;
  recipients?: Array<string>;
  sender?: string;
  snippet?: string;
  subject?: string;
  threadId?: string;
}
