import { DOCUMENT } from '@angular/common';
import { inject, Injectable } from '@angular/core';

const MAX_FILENAME_LENGTH = 120;
const URL_REVOKE_DELAY_MS = 1000;
const CONTROL_CHARACTERS_PATTERN = /[\u0000-\u001F\u007F]/g;
const UNSAFE_FILENAME_CHARACTERS_PATTERN = /[\\/"']/g;
const WHITESPACE_PATTERN = /\s+/g;

function sanitizeFilename(filename: string): string {
  const cleaned = filename
    .replace(CONTROL_CHARACTERS_PATTERN, '')
    .replace(UNSAFE_FILENAME_CHARACTERS_PATTERN, '')
    .replace(WHITESPACE_PATTERN, ' ')
    .trim()
    .slice(0, MAX_FILENAME_LENGTH)
    .trim();
  return cleaned.length > 0 ? cleaned : 'download';
}

@Injectable({ providedIn: 'root' })
export class FileSaverService {
  private readonly document = inject(DOCUMENT);

  save(blob: Blob, filename: string): void {
    const view = this.document.defaultView;
    if (view === null) {
      return;
    }
    const url = view.URL.createObjectURL(blob);
    let link: HTMLAnchorElement | null = null;
    try {
      link = this.document.createElement('a');
      link.href = url;
      link.download = sanitizeFilename(filename);
      link.rel = 'noopener';
      link.style.display = 'none';
      this.document.body.appendChild(link);
      link.click();
    } finally {
      link?.remove();
      setTimeout(() => {
        view.URL.revokeObjectURL(url);
      }, URL_REVOKE_DELAY_MS);
    }
  }
}
