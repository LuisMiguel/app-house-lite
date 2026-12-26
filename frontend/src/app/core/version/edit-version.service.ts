import { Injectable } from '@angular/core';

function isValidVersion(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}

@Injectable({ providedIn: 'root' })
export class EditVersionService {
  private readonly versions = new Map<string, number>();

  set(key: string, version: number): void {
    if (!isValidVersion(version)) {
      throw new Error('Edit version must be a non-negative integer');
    }
    this.versions.set(key, version);
  }

  get(key: string): number | null {
    return this.versions.get(key) ?? null;
  }

  withVersion<T extends object>(key: string, payload: T): T & { version: number } {
    const version = this.versions.get(key);
    if (version === undefined) {
      throw new Error(`Edit version is not set for ${key}`);
    }
    return { ...payload, version };
  }

  applySaved(key: string, saved: { version?: number } | number): number {
    const version = typeof saved === 'number' ? saved : saved.version;
    if (!isValidVersion(version)) {
      throw new Error(`Saved entity for ${key} does not include a valid version`);
    }
    this.versions.set(key, version);
    return version;
  }

  clear(key: string): void {
    this.versions.delete(key);
  }
}
