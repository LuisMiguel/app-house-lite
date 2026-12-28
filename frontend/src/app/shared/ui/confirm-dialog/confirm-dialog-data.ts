export interface ConfirmDialogData {
  titleKey: string;
  messageKey: string;
  messageParams?: Readonly<Record<string, unknown>>;
  confirmKey?: string;
  cancelKey?: string;
  confirmTone?: 'primary' | 'warn';
}
