/* tslint:disable */
/* eslint-disable */
import { MailFilterCriteriaDto } from '../models/mail-filter-criteria-dto';
export interface CreateMailFilterRequest {
  accountId: number;
  criteria: MailFilterCriteriaDto;
  description?: string;
  name: string;
  periodicityMinutes: number;
  processorCode: string;
}
