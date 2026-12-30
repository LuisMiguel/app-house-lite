/* tslint:disable */
/* eslint-disable */
export interface MailAccountResponse {
  connectedAt?: string;
  createdAt?: string;
  description?: string;
  email?: string;
  groupId?: number;
  id?: number;
  lastErrorAt?: string;
  lastErrorMessage?: string;
  name?: string;
  status?: 'PENDING_AUTH' | 'CONNECTED' | 'ERROR' | 'DISABLED';
  version?: number;
}
