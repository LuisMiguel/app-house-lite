/* tslint:disable */
/* eslint-disable */
export interface MailMessageAttachmentResponse {
  downloadedAt?: string;
  filename?: string;
  id?: number;
  mimeType?: string;
  partId?: string;
  sha256?: string;
  sizeBytes?: number;
  status?: 'NOT_DOWNLOADED' | 'DOWNLOADED' | 'PURGED' | 'ERROR';
}
