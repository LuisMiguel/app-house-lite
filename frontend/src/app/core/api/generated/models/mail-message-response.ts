/* tslint:disable */
/* eslint-disable */
export interface MailMessageResponse {
  accountId?: number;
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
