#!/usr/bin/env python3
"""Cobertura de línea (JaCoCo) del código Java nuevo o modificado respecto a una rama base.

Uso:  python3 scripts/jacoco-coverage.py [--csv RUTA] [--base RAMA] [--min 80]

- Lee el CSV de JaCoCo y los ficheros .java de src/main cambiados desde la base.
- Granularidad de CLASE (JaCoCo CSV no da líneas): cuenta las líneas de las clases
  tocadas, incluidas las no modificadas de esas clases. Para cobertura exacta de
  código nuevo usa las medidas "new code" de SonarQube.
- Las clases sin datos en JaCoCo (interfaces, records sin lógica...) se listan aparte.
Solo lectura: no modifica nada.
"""
import argparse, csv, subprocess, sys, os


def git(*args):
    r = subprocess.run(["git", *args], capture_output=True, text=True)
    return r.returncode, r.stdout.strip()


def resolve_base(base):
    if base:
        return base
    for cand in ("origin/main", "main", "origin/master", "master"):
        rc, out = git("merge-base", "HEAD", cand)
        if rc == 0 and out:
            return out
    sys.exit("No se pudo determinar la rama base; usa --base <rama|commit>.")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--csv", default="backend/target/site/jacoco/jacoco.csv")
    ap.add_argument("--base", default=None)
    ap.add_argument("--min", type=float, default=80.0)
    a = ap.parse_args()

    if not os.path.isfile(a.csv):
        sys.exit(f"No existe {a.csv}: ejecuta antes las pruebas con JaCoCo (mvn verify).")

    base = resolve_base(a.base)
    rc, out = git("diff", "--name-only", "--diff-filter=AMR", f"{base}...HEAD", "--", "*.java")
    changed = [f for f in out.splitlines() if "/src/main/java/" in f]
    rc2, wt = git("diff", "--name-only", "--diff-filter=AMR", "--", "*.java")  # cambios sin commitear
    changed += [f for f in wt.splitlines() if "/src/main/java/" in f and f not in changed]

    rows = list(csv.DictReader(open(a.csv, newline="")))
    by_pkg = {}
    for r in rows:
        by_pkg.setdefault(r["PACKAGE"], []).append(r)

    cov = miss = 0
    detail, nodata = [], []
    for f in sorted(set(changed)):
        rel = f.split("/src/main/java/", 1)[1]
        pkg = os.path.dirname(rel).replace("/", ".")
        stem = os.path.splitext(os.path.basename(rel))[0]
        hit = [r for r in by_pkg.get(pkg, []) if r["CLASS"] == stem or r["CLASS"].startswith(stem + "$")]
        if not hit:
            nodata.append(f)
            continue
        lm = sum(int(r["LINE_MISSED"]) for r in hit)
        lc = sum(int(r["LINE_COVERED"]) for r in hit)
        miss += lm
        cov += lc
        detail.append((f, lc, lm))

    g_cov = sum(int(r["LINE_COVERED"]) for r in rows)
    g_miss = sum(int(r["LINE_MISSED"]) for r in rows)
    print(f"base={base[:12]} csv={a.csv}")
    for f, lc, lm in detail:
        t = lc + lm
        print(f"  {100 * lc / t if t else 100:6.1f}%  {lc}/{t}  {f}")
    for f in nodata:
        print(f"  sin datos JaCoCo  {f}")
    tot = cov + miss
    if tot:
        pct = 100 * cov / tot
        print(f"NUEVO/MODIFICADO (nivel clase): {pct:.1f}% ({cov}/{tot} líneas) umbral {a.min:.0f}% -> {'CUMPLE' if pct >= a.min else 'NO CUMPLE'}")
    else:
        print("NUEVO/MODIFICADO: sin clases medibles (¿solo tests, docs o interfaces?). No se puede dar un porcentaje.")
    if g_cov + g_miss:
        print(f"GLOBAL (informativo): {100 * g_cov / (g_cov + g_miss):.1f}% ({g_cov}/{g_cov + g_miss} líneas)")


if __name__ == "__main__":
    main()
