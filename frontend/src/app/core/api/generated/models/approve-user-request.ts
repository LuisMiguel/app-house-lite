/* tslint:disable */
/* eslint-disable */
export interface ApproveUserRequest {
  groupId: number;
  modules?: {
[key: string]: 'NO_ACCESS' | 'READER' | 'ADMIN';
};
}
