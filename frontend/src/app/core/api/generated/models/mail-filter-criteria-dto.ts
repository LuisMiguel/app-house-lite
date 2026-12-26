/* tslint:disable */
/* eslint-disable */
import { AttachmentCriteriaDto } from '../models/attachment-criteria-dto';
import { TextCriterionDto } from '../models/text-criterion-dto';
export interface MailFilterCriteriaDto {
  attachment?: AttachmentCriteriaDto;
  hasAttachment?: boolean;
  receivedFrom?: string;
  sender?: TextCriterionDto;
  subject?: TextCriterionDto;
}
