#!/usr/bin/env python3
"""Consulta OSV (querybatch) para las dependencias npm de un package-lock.json v3.

Uso: python3 scripts/osv-check-npm.py [ruta/package-lock.json]
Por defecto usa frontend/package-lock.json.
La primera consulta es siempre el control (log4j-core 2.14.1, Maven): debe
devolver avisos; si no, la consulta no es fiable y el script termina con codigo 2.
Devuelve 3 si hay avisos en paquetes npm y 0 solo si el control es positivo y
no hay avisos. Los lotes llevan como maximo 999 consultas de paquetes (1000
en el primer lote, que incluye el control).
"""
import json
import sys
import urllib.error
import urllib.request
from pathlib import Path

API = "https://api.osv.dev/v1/querybatch"
ROOT = Path(__file__).resolve().parent.parent
DEFAULT_LOCKFILE = ROOT / "frontend" / "package-lock.json"
CONTROL = {
    "package": {"ecosystem": "Maven", "name": "org.apache.logging.log4j:log4j-core"},
    "version": "2.14.1",
}
MAX_PACKAGE_QUERIES_PER_BATCH = 999


def post(payload):
    req = urllib.request.Request(
        API,
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json"},
    )
    with urllib.request.urlopen(req, timeout=180) as response:
        return json.loads(response.read().decode("utf-8"))


def package_name(entry_path):
    marker = "node_modules/"
    index = entry_path.rfind(marker)
    if index < 0:
        return None
    name = entry_path[index + len(marker):]
    return name or None


def read_lockfile(path):
    with path.open(encoding="utf-8") as handle:
        data = json.load(handle)
    if data.get("lockfileVersion") != 3 or not isinstance(data.get("packages"), dict):
        raise ValueError("se esperaba un package-lock.json con lockfileVersion 3 y 'packages'")
    unique = set()
    for entry_path, entry in data["packages"].items():
        if not isinstance(entry, dict):
            continue
        version = entry.get("version")
        if not version:
            continue
        name = package_name(entry_path)
        if not name:
            continue
        unique.add((name, version))
    return sorted(unique)


def main(argv):
    lockfile = Path(argv[1]) if len(argv) > 1 else DEFAULT_LOCKFILE
    try:
        packages = read_lockfile(lockfile)
    except (OSError, ValueError, json.JSONDecodeError) as exc:
        print(f"ERROR leyendo {lockfile}: {exc}")
        return 1

    print(f"fichero: {lockfile}")
    print(f"paquetes unicos: {len(packages)}")

    total_warnings = 0
    batches = [
        packages[start:start + MAX_PACKAGE_QUERIES_PER_BATCH]
        for start in range(0, len(packages), MAX_PACKAGE_QUERIES_PER_BATCH)
    ] or [[]]
    for index, batch in enumerate(batches):
        queries = [
            {
                "package": {"ecosystem": "npm", "name": name},
                "version": version,
            }
            for name, version in batch
        ]
        has_control = index == 0
        if has_control:
            queries = [CONTROL] + queries
        try:
            results = post({"queries": queries}).get("results", [])
        except (OSError, ValueError, urllib.error.URLError) as exc:
            print(f"ERROR consultando OSV: {exc}")
            return 1
        if len(results) != len(queries):
            print(f"ERROR respuesta OSV incompleta: {len(results)}/{len(queries)} resultados")
            return 1
        if has_control:
            control_vulns = results[0].get("vulns", [])
            print(
                f"CONTROL log4j-core:2.14.1 -> {len(control_vulns)} avisos "
                f"ids={[v.get('id') for v in control_vulns]}"
            )
            if not control_vulns:
                print("CONTROL SIN AVISOS: consulta no fiable")
                return 2
            results = results[1:]
        for (name, version), result in zip(batch, results):
            vulns = result.get("vulns", [])
            if vulns:
                total_warnings += len(vulns)
                ids = [v.get("id") for v in vulns]
                print(f"  {name}@{version} -> {len(vulns)} avisos ids={ids}")

    print(f"AVISOS EN PAQUETES: {total_warnings}")
    return 0 if total_warnings == 0 else 3


if __name__ == "__main__":
    sys.exit(main(sys.argv))
