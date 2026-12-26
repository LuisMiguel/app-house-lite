/* tslint:disable */
/* eslint-disable */
import { ErrorDetail } from '../models/error-detail';
import { FieldErrorDetail } from '../models/field-error-detail';
export interface ErrorResponse {
  code?: string;
  details?: Array<ErrorDetail>;
  fieldErrors?: Array<FieldErrorDetail>;
  message?: string;
  path?: string;
  status?: number;
  timestamp?: string;
}
