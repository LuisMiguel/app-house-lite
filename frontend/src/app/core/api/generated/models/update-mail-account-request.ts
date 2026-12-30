/* tslint:disable */
/* eslint-disable */
export interface UpdateMailAccountRequest {
  description?: string;
  name: string;
  status?: 'PENDING_AUTH' | 'CONNECTED' | 'ERROR' | 'DISABLED';
  version: number;
}
