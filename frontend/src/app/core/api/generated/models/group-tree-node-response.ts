/* tslint:disable */
/* eslint-disable */
export interface GroupTreeNodeResponse {
  children?: Array<GroupTreeNodeResponse>;
  createdAt?: string;
  description?: string;
  id?: number;
  name?: string;
  parentId?: number;
  version?: number;
}
