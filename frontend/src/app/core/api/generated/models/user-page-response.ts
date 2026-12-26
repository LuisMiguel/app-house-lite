/* tslint:disable */
/* eslint-disable */
import { UserResponse } from '../models/user-response';
export interface UserPageResponse {
  content?: Array<UserResponse>;
  page?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
}
