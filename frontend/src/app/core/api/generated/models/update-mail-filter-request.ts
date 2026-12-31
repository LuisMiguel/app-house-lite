/* tslint:disable */
/* eslint-disable */
import { MailFilterCriteriaDto } from '../models/mail-filter-criteria-dto';
export interface UpdateMailFilterRequest {
  accountId: number;

  /**
   * Elimina la contraseña guardada si es true; incompatible con processorPassword no vacío
   */
  clearProcessorPassword?: boolean;
  criteria: MailFilterCriteriaDto;
  description?: string;
  name: string;
  periodicityMinutes: number;
  processorCode: string;

  /**
   * Nueva contraseña de apertura de PDFs; omitir o vacío conserva la actual
   */
  processorPassword?: string;
  version: number;
}
