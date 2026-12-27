/* tslint:disable */
/* eslint-disable */
import { UserModuleResponse } from '../models/user-module-response';
export interface UserDetailResponse {
  approvedAt?: string;
  createdAt?: string;
  email?: string;
  firstName?: string;
  groupId?: number;
  id?: number;

  /**
   * Fecha del último acceso; null si el usuario nunca ha accedido
   */
  lastAccessAt?: string;
  lastName?: string;
  modules?: Array<UserModuleResponse>;
  status?: 'PENDING' | 'APPROVED' | 'REJECTED' | 'DISABLED';
  version?: number;
}
