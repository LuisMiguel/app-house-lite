#!/usr/bin/env python3
"""Siguiente ID libre de hallazgo (numeración global) leyendo docs/reports.

Uso: python3 scripts/next-finding-id.py [--dir docs/reports]
Salida (una línea por prefijo): PREFIJO ultimo=NNN siguiente=NNN
Prefijos: VAL, SEC, DEP, REV, RSK.
"""
import argparse
import pathlib
import re

PREFIXES = ("VAL", "SEC", "DEP", "REV", "RSK")
PAT = re.compile(r"\b(VAL|SEC|DEP|REV|RSK)-(\d{3,})\b")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dir", default="docs/reports")
    args = ap.parse_args()
    last = {p: 0 for p in PREFIXES}
    files = sorted(pathlib.Path(args.dir).rglob("*.md"))
    for f in files:
        for m in PAT.finditer(f.read_text(encoding="utf-8", errors="replace")):
            n = int(m.group(2))
            if n > last[m.group(1)]:
                last[m.group(1)] = n
    print(f"ficheros revisados: {len(files)} en {args.dir}")
    for p in PREFIXES:
        print(f"{p} ultimo={last[p]:03d} siguiente={last[p] + 1:03d}")


if __name__ == "__main__":
    main()
