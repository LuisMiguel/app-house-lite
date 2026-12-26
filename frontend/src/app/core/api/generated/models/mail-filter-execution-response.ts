/* tslint:disable */
/* eslint-disable */
export interface MailFilterExecutionResponse {
  attempts?: number;
  filterId?: number;
  lastAttemptAt?: string;
  lastError?: string;
  messageId?: number;
  nextAttemptAt?: string;
  processedAt?: string;
  receivedAt?: string;
  sender?: string;
  status?: 'PENDING' | 'PROCESSED' | 'ERROR' | 'FAILED';
  subject?: string;
}
