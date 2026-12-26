/* tslint:disable */
/* eslint-disable */
export interface UpdateMailAccountRequest {
  name: string;
  status?: 'PENDING_AUTH' | 'CONNECTED' | 'ERROR' | 'DISABLED';
  version: number;
}
