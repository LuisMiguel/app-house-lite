/* tslint:disable */
/* eslint-disable */
export interface MailFilterRunResponse {
  actorId?: number;
  errorCount?: number;
  filterId?: number;
  finishedAt?: string;
  id?: number;
  processedCount?: number;
  result?: 'SUCCESS' | 'PARTIAL' | 'FAILED';
  startedAt?: string;
  trigger?: 'SCHEDULED' | 'MANUAL';
}
