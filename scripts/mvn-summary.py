#!/usr/bin/env python3
"""Resumen compacto de un log de Maven (solo lectura).

Uso: python3 scripts/mvn-summary.py <log> [--wait SEGUNDOS] [--max-fails N] [--detail [N]]

Genera el log con: ./mvnw -B -ntp -l <log> <objetivos>
Muestra: estado del build (o "EN CURSO"), tiempo, totales de tests, tests fallidos con
su mensaje, errores de compilacion, el primer 'Failed to execute goal', cobertura
JaCoCo y resultado de Sonar. Con --wait espera (sondeando cada 5 s) hasta que el log
tenga BUILD SUCCESS/FAILURE o venza el plazo. Con --detail muestra, para los primeros N
tests fallidos (3 por defecto), el mensaje de la excepcion, las lineas "Caused by" y las
primeras llamadas de la traza que no son de librerias, con cada linea recortada; es lo
que hace falta para diagnosticar sin leer el log entero.
"""
import argparse
import os
import re
import sys
import time

TOTALS = re.compile(r"Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)\s*$")
CLASS_FAIL = re.compile(r"Tests run: \d+, Failures: \d+, Errors: \d+, Skipped: \d+.*(?:FAILURE|ERROR)!.* -- in (\S+)")
TEST_FAIL = re.compile(r"^\[ERROR\] (\S+) -- Time elapsed: .*<<< (FAILURE|ERROR)!")
COMPILE = re.compile(r"^\[ERROR\] (/\S+\.\w+):\[(\d+),(\d+)\] (.*)")
SUMMARY_ITEM = re.compile(r"^\[ERROR\]   (\S+?:\d+)\s*(.*)")
LIBS = ("java.", "jdk.", "sun.", "org.junit", "org.springframework", "org.apache", "org.mockito",
        "org.hibernate", "net.bytebuddy", "io.netty", "jakarta.", "org.assertj", "com.fasterxml",
        "org.opentest4j", "org.hamcrest", "com.sun.", "reactor.", "kotlin.")


def read(path):
    try:
        with open(path, encoding="utf-8", errors="replace") as fh:
            return fh.read().splitlines()
    except OSError:
        return None


def finished(lines):
    return any(l.startswith("[INFO] BUILD ") or l.startswith("[ERROR] BUILD ") for l in lines)


def cut(s, n=200):
    s = s.strip()
    return s if len(s) <= n else s[: n - 3] + "..."


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("log")
    ap.add_argument("--wait", type=int, default=0)
    ap.add_argument("--max-fails", type=int, default=15)
    ap.add_argument("--detail", nargs="?", const=3, type=int, default=0)
    a = ap.parse_args()

    deadline = time.time() + a.wait
    lines = read(a.log)
    while a.wait and (lines is None or not finished(lines)) and time.time() < deadline:
        time.sleep(5)
        lines = read(a.log)
    if lines is None:
        print(f"No existe el log: {a.log}")
        return 1

    size_kb = os.path.getsize(a.log) // 1024
    status, total_time = None, None
    for l in lines:
        m = re.search(r"BUILD (SUCCESS|FAILURE)", l)
        if m:
            status = m.group(1)
        m = re.search(r"Total time:\s+(.*)", l)
        if m:
            total_time = m.group(1).strip()
    if status:
        print(f"BUILD {status}" + (f"  ({total_time})" if total_time else "") + f"   log: {size_kb} KB")
    else:
        last = next((cut(l, 150) for l in reversed(lines) if l.strip()), "")
        print(f"BUILD EN CURSO (sin BUILD SUCCESS/FAILURE todavia)   log: {size_kb} KB")
        print(f"ultima linea: {last}")

    totals = [m.groups() for l in lines if (m := TOTALS.search(re.sub(r"^\[\w+\] ", "", l)))]
    if totals:
        run, fail, err, skip = totals[-1]
        print(f"tests: {run} ejecutados, {fail} fallos, {err} errores, {skip} omitidos"
              + (f"  (bloques de totales: {len(totals)})" if len(totals) > 1 else ""))
    else:
        print("tests: sin linea de totales")

    fails, seen = [], set()
    for i, l in enumerate(lines):
        m = TEST_FAIL.match(l)
        if m and m.group(1) not in seen:
            seen.add(m.group(1))
            msg = " ".join(x.strip() for x in lines[i + 1:i + 3] if x.strip() and not x.startswith("\tat "))
            fails.append(f"{m.group(1)} [{m.group(2)}] {cut(msg)}")
    if not fails:
        for l in lines:
            m = SUMMARY_ITEM.match(l)
            if m and m.group(1) not in seen:
                seen.add(m.group(1))
                fails.append(f"{m.group(1)} {cut(m.group(2))}")
    if a.detail:
        shown = 0
        for i, l in enumerate(lines):
            m = TEST_FAIL.match(l)
            if not m:
                continue
            block = []
            for x in lines[i + 1:i + 400]:
                if x.startswith("[") or re.match(r"^\d{4}-\d\d-\d\dT", x):
                    break
                block.append(x)
            msgs = [cut(x, 220) for x in block if x.strip() and not x.lstrip().startswith("at ")
                    and not x.startswith("Caused by:")][:5]
            caused = [cut(x, 220) for x in block if x.startswith("Caused by:")][:3]
            frames = []
            for x in block:
                t = x.strip()
                if t.startswith("at ") and not t[3:].startswith(LIBS):
                    frames.append(cut(t, 160))
                if len(frames) >= 6:
                    break
            if shown == 0:
                print("\ndetalle de fallos:")
            shown += 1
            print(f"  [{shown}] {m.group(1)}")
            for x in msgs:
                print(f"      {x}")
            for x in caused:
                print(f"      {x}")
            for x in frames:
                print(f"      {x}")
            if shown >= a.detail:
                break
    classes = sorted({m.group(1) for l in lines if (m := CLASS_FAIL.search(l))})
    if fails or classes:
        print(f"\nfallos ({len(fails)}):")
        for f in fails[: a.max_fails]:
            print(f"  {f}")
        if len(fails) > a.max_fails:
            print(f"  ... {len(fails) - a.max_fails} mas")
        if classes:
            print("  clases con fallos: " + ", ".join(c.split(".")[-1] for c in classes))

    comp = []
    for l in lines:
        m = COMPILE.match(l)
        if m:
            comp.append(f"{os.path.basename(m.group(1))}:{m.group(2)} {cut(m.group(4), 160)}")
    if comp:
        print(f"\nerrores de compilacion ({len(comp)}):")
        for c in comp[:10]:
            print(f"  {c}")

    goal = next((cut(l, 300) for l in lines if l.startswith("[ERROR] Failed to execute goal")), None)
    if goal:
        print(f"\n{goal}")

    cov = [l for l in lines if "coverage checks have been met" in l or "Rule violated" in l]
    if cov:
        print("\njacoco: " + cut(re.sub(r"^\[\w+\] ", "", cov[-1]), 200))
    sonar = [l for l in lines if "ANALYSIS SUCCESSFUL" in l or "QUALITY GATE" in l.upper()]
    if sonar:
        print("sonar: " + cut(re.sub(r"^\[\w+\] [\d:.]+ ", "", sonar[-1]), 200))
    return 0 if status == "SUCCESS" else (3 if status == "FAILURE" else 4)


if __name__ == "__main__":
    sys.exit(main())
