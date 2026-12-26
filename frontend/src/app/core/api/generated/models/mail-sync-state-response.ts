/* tslint:disable */
/* eslint-disable */
export interface MailSyncStateResponse {
  accountId?: number;
  inProgress?: boolean;
  lastSyncAt?: string;
  newMessagesCount?: number;
  result?: 'SUCCESS' | 'PARTIAL' | 'FAILED';
  watermark?: string;
}
