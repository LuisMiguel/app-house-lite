/* tslint:disable */
/* eslint-disable */
import { MailFilterCriteriaDto } from '../models/mail-filter-criteria-dto';
export interface MailFilterResponse {
  accountId?: number;
  active?: boolean;
  createdAt?: string;
  criteria?: MailFilterCriteriaDto;
  description?: string;
  groupId?: number;

  /**
   * Indica si el filtro tiene contraseña de procesado configurada
   */
  hasProcessorPassword?: boolean;
  id?: number;
  name?: string;
  periodicityMinutes?: number;
  processorCode?: string;
  version?: number;
}
