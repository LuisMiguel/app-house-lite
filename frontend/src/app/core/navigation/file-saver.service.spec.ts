import { DOCUMENT } from '@angular/common';
import { TestBed } from '@angular/core/testing';

import { FileSaverService } from './file-saver.service';

interface FakeAnchor {
  href: string;
  download: string;
  rel: string;
  style: Record<string, string>;
  click: ReturnType<typeof vi.fn>;
  remove: ReturnType<typeof vi.fn>;
}

interface FakeDocumentSetup {
  readonly document: Document;
  readonly anchor: FakeAnchor;
  readonly createElement: ReturnType<typeof vi.fn>;
  readonly appendChild: ReturnType<typeof vi.fn>;
  readonly createObjectURL: ReturnType<typeof vi.fn>;
  readonly revokeObjectURL: ReturnType<typeof vi.fn>;
}

function setupDocument(options: { defaultView?: boolean } = {}): FakeDocumentSetup {
  const anchor: FakeAnchor = {
    href: '',
    download: '',
    rel: '',
    style: {},
    click: vi.fn(),
    remove: vi.fn(),
  };
  const createElement = vi.fn((tagName: string) => {
    if (tagName !== 'a') {
      throw new Error(`Unexpected element: ${tagName}`);
    }
    return anchor;
  });
  const appendChild = vi.fn();
  const createObjectURL = vi.fn(() => 'blob:mock-url');
  const revokeObjectURL = vi.fn();
  const fakeDocument = {
    defaultView:
      options.defaultView === false
        ? null
        : { URL: { createObjectURL, revokeObjectURL } },
    createElement,
    body: { appendChild },
  };

  return {
    document: fakeDocument as unknown as Document,
    anchor,
    createElement,
    appendChild,
    createObjectURL,
    revokeObjectURL,
  };
}

function configure(setup: FakeDocumentSetup): FileSaverService {
  TestBed.configureTestingModule({
    providers: [{ provide: DOCUMENT, useValue: setup.document }],
  });
  return TestBed.inject(FileSaverService);
}

describe('FileSaverService', () => {
  it('creates a blob URL, clicks a download anchor and revokes the URL later', async () => {
    vi.useFakeTimers();
    try {
      const setup = setupDocument();
      const service = configure(setup);
      const blob = new Blob(['content'], { type: 'text/plain' });

      service.save(blob, '  report.pdf  ');

      expect(setup.createObjectURL).toHaveBeenCalledWith(blob);
      expect(setup.createElement).toHaveBeenCalledWith('a');
      expect(setup.anchor.href).toBe('blob:mock-url');
      expect(setup.anchor.download).toBe('report.pdf');
      expect(setup.anchor.rel).toBe('noopener');
      expect(setup.anchor.style['display']).toBe('none');
      expect(setup.appendChild).toHaveBeenCalledWith(setup.anchor);
      expect(setup.anchor.click).toHaveBeenCalledTimes(1);
      expect(setup.anchor.remove).toHaveBeenCalledTimes(1);
      expect(setup.revokeObjectURL).not.toHaveBeenCalled();
      await vi.advanceTimersByTimeAsync(1000);
      expect(setup.revokeObjectURL).toHaveBeenCalledWith('blob:mock-url');
    } finally {
      vi.useRealTimers();
    }
  });

  it('sanitizes the download filename and falls back when empty', () => {
    const setup = setupDocument();
    const service = configure(setup);
    const blob = new Blob(['content']);

    service.save(blob, 'a/b\\c"d\u0000.txt');
    expect(setup.anchor.download).toBe('abcd.txt');

    service.save(blob, '   ');
    expect(setup.anchor.download).toBe('download');
  });

  it('revokes the object URL even when clicking the anchor fails', async () => {
    vi.useFakeTimers();
    try {
      const setup = setupDocument();
      setup.anchor.click.mockImplementation(() => {
        throw new Error('click failed');
      });
      const service = configure(setup);

      expect(() => service.save(new Blob(['content']), 'report.pdf')).toThrow('click failed');
      await vi.advanceTimersByTimeAsync(1000);
      expect(setup.revokeObjectURL).toHaveBeenCalledWith('blob:mock-url');
    } finally {
      vi.useRealTimers();
    }
  });

  it('does nothing when there is no default view', () => {
    const setup = setupDocument({ defaultView: false });
    const service = configure(setup);

    expect(() => service.save(new Blob(['content']), 'report.pdf')).not.toThrow();
    expect(setup.createObjectURL).not.toHaveBeenCalled();
    expect(setup.createElement).not.toHaveBeenCalled();
  });
});
