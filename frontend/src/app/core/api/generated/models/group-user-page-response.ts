/* tslint:disable */
/* eslint-disable */
import { GroupUserResponse } from '../models/group-user-response';
export interface GroupUserPageResponse {
  content?: Array<GroupUserResponse>;
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}
