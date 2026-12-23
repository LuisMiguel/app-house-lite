#!/usr/bin/env python3
"""Consulta OSV (querybatch, solo ids) para dependencias Maven.

Uso: python3 scripts/osv-check.py <deps1.txt> [<deps2.txt> ...]
Cada fichero es la salida de `mvn dependency:list -DoutputFile=<fichero>`.
La primera consulta es siempre el control (log4j-core 2.14.1): debe devolver
avisos; si no, la consulta no es fiable y el script termina con código 2.
"""
import json
import re
import sys
import urllib.request

API = "https://api.osv.dev/v1/querybatch"
PAT = re.compile(r"^\s+([^:]+):([^:]+):jar:([^:]+):(compile|runtime|provided|test)\s")
CONTROL = {"package": {"ecosystem": "Maven", "name": "org.apache.logging.log4j:log4j-core"},
           "version": "2.14.1"}


def post(payload):
    req = urllib.request.Request(
        API, data=json.dumps(payload).encode(),
        headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=180) as r:
        return json.loads(r.read().decode())


def main():
    files = sys.argv[1:]
    if not files:
        print(__doc__)
        return 1
    deps = {}
    for path in files:
        with open(path, encoding="utf-8") as fh:
            for line in fh:
                m = PAT.match(line)
                if m:
                    deps.setdefault((m.group(1), m.group(2), m.group(3)), set()).add(m.group(4))
    ordered = sorted(deps.items())
    print(f"ficheros: {', '.join(files)}")
    print(f"coordenadas Maven unicas: {len(ordered)}")
    queries = [CONTROL] + [
        {"package": {"ecosystem": "Maven", "name": f"{g}:{a}"}, "version": v}
        for (g, a, v), _ in ordered]
    results = post({"queries": queries}).get("results", [])
    control = results[0].get("vulns", []) if results else []
    print(f"CONTROL log4j-core:2.14.1 -> {len(control)} avisos")
    if not control:
        print("CONTROL SIN AVISOS: consulta no fiable")
        return 2
    total = 0
    for ((g, a, v), scopes), res in zip(ordered, results[1:]):
        vulns = res.get("vulns", [])
        if vulns:
            total += len(vulns)
            print(f"  {g}:{a}:{v} scopes={sorted(scopes)} -> {len(vulns)} ids={[x.get('id') for x in vulns]}")
    print(f"VULNERABILIDADES (ids): {total}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
