#!/usr/bin/env python3
"""Escaneo de secretos y de lineas anadidas (solo lectura; nunca imprime valores).

Uso:
  python3 scripts/secret-scan.py                 # todos los ficheros versionados
  python3 scripts/secret-scan.py --base <ref>    # solo lineas anadidas vs merge-base (+ arbol de trabajo)
  Opciones: --exclude <prefijo> (repetible), --include-docs, --max N

Muestra fichero:linea, categoria y, como mucho, el nombre de la clave y la longitud del
valor. Con --base tambien marca TODO/FIXME, System.out, printStackTrace, console.log,
@SuppressWarnings y debugger en las lineas anadidas (fuera de tests).
Codigos de salida: 0 sin secretos confirmados, 5 con secretos confirmados.
"""
import argparse
import re
import subprocess
import sys

EXCLUDE = ["docs/", "node_modules/", "target/", "dist/", ".angular/", "coverage/",
           "scripts/secret-scan.py", "package-lock.json"]
SKIP_EXT = (".png", ".jpg", ".jpeg", ".gif", ".ico", ".svg", ".woff", ".woff2", ".ttf",
            ".jar", ".class", ".zip", ".gz", ".pdf", ".lock", ".min.js", ".map")
ENVFILE = re.compile(r"(^|/)\.env($|\.)")
ENV_OK = re.compile(r"\.(example|sample|template|dist)$")
TOKENS = [
    ("google-client-secret", re.compile(r"GOCSPX-[A-Za-z0-9_-]{20,}")),
    ("google-api-key", re.compile(r"AIza[0-9A-Za-z_-]{30,}")),
    ("google-oauth-token", re.compile(r"ya29\.[0-9A-Za-z_-]{20,}")),
    ("github-token", re.compile(r"\b(ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{30,}")),
    ("aws-access-key", re.compile(r"\bAKIA[0-9A-Z]{16}\b")),
    ("slack-token", re.compile(r"\bxox[abprs]-[A-Za-z0-9-]{10,}")),
    ("sonar-token", re.compile(r"\bsq[pua]_[a-f0-9]{30,}")),
    ("clave-privada", re.compile(r"-----BEGIN [A-Z ]*PRIVATE KEY-----")),
    ("jwt", re.compile(r"\beyJ[A-Za-z0-9_-]{10,}\.eyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}")),
    ("credenciales-en-url", re.compile(r"://[^/\s:@]+:[^/\s:@${}]{3,}@")),
]
KEYVAL = re.compile(
    r"""(?ix)
    (?P<key>[\w.-]*(?:password|passwd|secret|token|api[_-]?key|private[_-]?key|client[_-]?secret)[\w.-]*)
    \s*[:=]\s*
    ["']?(?P<val>[^\s"',;#]+)""")
PLACEHOLDER = re.compile(
    r"(?i)^(\$\{.*|\$\(.*|<.*>|\{\{.*|%.*|xxx+|\*+|\.\.\.|changeme|change-me|example.*|dummy.*|"
    r"placeholder.*|your[-_].*|test|secret|password|none|null|false|true|"
    r"[a-z_]+\(.*|.*getenv.*|.*environment.*|.*System\..*)$")
LINT = [
    ("TODO/FIXME", re.compile(r"\b(TODO|FIXME|XXX)\b"), True),
    ("System.out", re.compile(r"System\.(out|err)\.print"), False),
    ("printStackTrace", re.compile(r"\.printStackTrace\("), False),
    ("console.log", re.compile(r"\bconsole\.(log|debug)\("), False),
    ("@SuppressWarnings", re.compile(r"@SuppressWarnings"), False),
    ("debugger", re.compile(r"^\s*debugger;?\s*$"), False),
]


def git(*args):
    r = subprocess.run(["git", *args], capture_output=True, text=True, errors="replace")
    return r.stdout if r.returncode == 0 else None


def excluded(path, excl):
    return any(path.startswith(e) or path == e for e in excl) or path.endswith(SKIP_EXT)


def is_test(path):
    return "/test/" in path or "/tests/" in path or path.endswith((".spec.ts", ".test.ts", "Test.java", "IT.java"))


def scan_line(path, no, line, secrets, review):
    for name, pat in TOKENS:
        if pat.search(line):
            secrets.append((path, no, name, ""))
    for m in KEYVAL.finditer(line):
        val = m.group("val")
        if len(val) >= 6 and not PLACEHOLDER.match(val) and not val.endswith(("(", ")")):
            kind = "valor-literal (test)" if is_test(path) else "valor-literal"
            review.append((path, no, kind, f"clave={m.group('key')} valor={len(val)} caracteres"))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--base")
    ap.add_argument("--exclude", action="append", default=[])
    ap.add_argument("--include-docs", action="store_true")
    ap.add_argument("--max", type=int, default=40)
    a = ap.parse_args()
    excl = [e for e in EXCLUDE if not (a.include_docs and e == "docs/")] + a.exclude

    if git("rev-parse", "--show-toplevel") is None:
        print("No es un repositorio git")
        return 1

    secrets, review, lint, envfiles = [], [], [], []
    tracked = (git("ls-files") or "").splitlines()
    for p in tracked:
        if ENVFILE.search(p) and not ENV_OK.search(p):
            envfiles.append(p)

    if a.base:
        mb = (git("merge-base", a.base, "HEAD") or a.base).strip()
        diff = git("diff", "-U0", "--no-color", mb) or ""
        path, no = None, 0
        for l in diff.splitlines():
            if l.startswith("+++ "):
                path = l[6:] if l.startswith("+++ b/") else None
            elif l.startswith("@@"):
                m = re.search(r"\+(\d+)", l)
                no = int(m.group(1)) - 1 if m else 0
            elif l.startswith("+") and not l.startswith("+++") and path:
                no += 1
                if excluded(path, excl):
                    continue
                body = l[1:]
                scan_line(path, no, body, secrets, review)
                if not is_test(path):
                    for name, pat, anywhere in LINT:
                        if pat.search(body):
                            lint.append((path, no, name, ""))
                elif LINT[0][1].search(body):
                    lint.append((path, no, LINT[0][0], ""))
        scope = f"lineas anadidas vs {a.base} (merge-base {mb[:7]}) y arbol de trabajo"
    else:
        for p in tracked:
            if excluded(p, excl):
                continue
            try:
                with open(p, encoding="utf-8", errors="strict") as fh:
                    for no, line in enumerate(fh, 1):
                        if len(line) < 2000:
                            scan_line(p, no, line, secrets, review)
            except (OSError, UnicodeDecodeError):
                continue
        scope = f"{len(tracked)} ficheros versionados"

    print(f"alcance: {scope}")
    print(f"ficheros .env versionados (que no son ejemplo): {len(envfiles)}")
    for p in envfiles:
        print(f"  {p}")
    print(f"secretos confirmados (patron de token): {len(secrets)}")
    for p, no, k, d in secrets[:a.max]:
        print(f"  {p}:{no}  {k}")
    print(f"a revisar (clave con valor literal): {len(review)}")
    for p, no, k, d in review[:a.max]:
        print(f"  {p}:{no}  {k}  {d}")
    if len(review) > a.max:
        print(f"  ... {len(review) - a.max} mas")
    if a.base:
        print(f"lint en lineas anadidas: {len(lint)}")
        for p, no, k, d in lint[:a.max]:
            print(f"  {p}:{no}  {k}")
    return 5 if (secrets or envfiles) else 0


if __name__ == "__main__":
    sys.exit(main())
