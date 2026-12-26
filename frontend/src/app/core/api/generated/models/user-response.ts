/* tslint:disable */
/* eslint-disable */
export interface UserResponse {
  approvedAt?: string;
  createdAt?: string;
  email?: string;
  firstName?: string;
  groupId?: number;
  id?: number;
  lastName?: string;
  status?: 'PENDING' | 'APPROVED' | 'REJECTED' | 'DISABLED';
  version?: number;
}
