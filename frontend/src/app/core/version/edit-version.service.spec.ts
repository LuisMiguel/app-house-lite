import { TestBed } from '@angular/core/testing';

import { EditVersionService } from './edit-version.service';

describe('EditVersionService', () => {
  let service: EditVersionService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(EditVersionService);
  });

  it('stores and returns versions by entity key including version 0', () => {
    service.set('user:1', 0);
    service.set('group:2', 7);

    expect(service.get('user:1')).toBe(0);
    expect(service.get('group:2')).toBe(7);
    expect(service.get('missing')).toBeNull();
  });

  it('injects the stored version into the payload overriding any stale value', () => {
    service.set('user:1', 3);

    const payload = service.withVersion('user:1', { name: 'Ana', version: 1 });

    expect(payload).toEqual({ name: 'Ana', version: 3 });
  });

  it('replaces the stored version with the one returned by the API', () => {
    service.set('user:1', 3);

    expect(service.applySaved('user:1', { version: 4 })).toBe(4);
    expect(service.get('user:1')).toBe(4);
    expect(service.withVersion('user:1', { name: 'Ana' })).toEqual({ name: 'Ana', version: 4 });

    service.applySaved('user:1', 5);
    expect(service.get('user:1')).toBe(5);
  });

  it('clears a stored version', () => {
    service.set('user:1', 3);

    service.clear('user:1');

    expect(service.get('user:1')).toBeNull();
  });

  it('rejects invalid versions and missing stored versions', () => {
    expect(() => service.set('user:1', -1)).toThrow('non-negative integer');
    expect(() => service.set('user:1', 1.5)).toThrow('non-negative integer');
    expect(() => service.withVersion('missing', { name: 'Ana' })).toThrow('not set');
    expect(() => service.applySaved('user:1', {})).toThrow('valid version');
    expect(() => service.applySaved('user:1', { version: -1 })).toThrow('valid version');
  });
});
