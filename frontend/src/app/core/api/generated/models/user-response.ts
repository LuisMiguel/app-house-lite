/* tslint:disable */
/* eslint-disable */
export interface UserResponse {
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
  status?: 'PENDING' | 'APPROVED' | 'REJECTED' | 'DISABLED';
  version?: number;
}
