import { DOCUMENT } from '@angular/common';
import { inject, Injectable } from '@angular/core';

export function isAbsoluteHttpsUrl(value: unknown): value is string {
  if (typeof value !== 'string' || value.length === 0 || value.trim() !== value) {
    return false;
  }
  try {
    const parsed = new URL(value);
    return parsed.protocol === 'https:' && parsed.hostname.length > 0;
  } catch {
    return false;
  }
}

@Injectable({ providedIn: 'root' })
export class ExternalNavigator {
  private readonly document = inject(DOCUMENT);

  navigate(url: string | null | undefined): boolean {
    if (!isAbsoluteHttpsUrl(url)) {
      return false;
    }
    const view = this.document.defaultView;
    if (view === null) {
      return false;
    }
    view.location.assign(url);
    return true;
  }
}
