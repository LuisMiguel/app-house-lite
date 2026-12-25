#!/usr/bin/env python3
"""Estado compacto del repositorio en una sola llamada (solo lectura).

Uso: python3 scripts/repo-state.py [--base <ref>] [--max-commits N] [--max-files N]

Muestra: rama, HEAD, base y distancia, estado del arbol de trabajo, commits desde
la base, ficheros cambiados respecto a la base (con +/-) y PR de la rama (si `gh`
esta disponible). Sustituye a git branch/status/log/diff --stat/gh pr list.
"""
import argparse
import subprocess

BASES = ("origin/main", "main", "origin/master", "master", "origin/develop", "develop")


def run(*cmd, timeout=30):
    try:
        r = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)
    except (OSError, subprocess.TimeoutExpired):
        return None
    return r.stdout.strip() if r.returncode == 0 else None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--base")
    ap.add_argument("--max-commits", type=int, default=15)
    ap.add_argument("--max-files", type=int, default=25)
    a = ap.parse_args()

    root = run("git", "rev-parse", "--show-toplevel")
    if not root:
        print("No es un repositorio git")
        return 1
    branch = run("git", "branch", "--show-current") or "(HEAD desacoplado)"
    head = run("git", "rev-parse", "--short", "HEAD") or "?"
    print(f"repo: {root}")
    print(f"rama: {branch}  HEAD: {head}")

    base = a.base
    if not base:
        for cand in BASES:
            if run("git", "rev-parse", "--verify", "--quiet", cand):
                if cand.split("/")[-1] != branch:
                    base = cand
                    break
    mb = run("git", "merge-base", base, "HEAD") if base else None
    if mb:
        lr = run("git", "rev-list", "--left-right", "--count", f"{base}...HEAD") or "? ?"
        behind, ahead = lr.split()[:2]
        print(f"base: {base} (merge-base {mb[:7]})  adelante: {ahead}  atras: {behind}")
    else:
        print("base: no determinada (usa --base <ref>)")

    st = run("git", "status", "--short") or ""
    lines = [l for l in st.splitlines() if l]
    mod = [l for l in lines if not l.startswith("??")]
    new = [l for l in lines if l.startswith("??")]
    print(f"arbol: {len(mod)} modificados, {len(new)} sin seguimiento"
          + (" (limpio)" if not lines else ""))
    for l in lines[:15]:
        print(f"  {l}")
    if len(lines) > 15:
        print(f"  ... {len(lines) - 15} mas")

    if mb:
        log = run("git", "log", "--oneline", f"-{a.max_commits}", f"{mb}..HEAD") or ""
        total = run("git", "rev-list", "--count", f"{mb}..HEAD") or "0"
        print(f"\ncommits desde la base ({total}):")
        for l in log.splitlines():
            print(f"  {l}")
        if int(total) > a.max_commits:
            print(f"  ... {int(total) - a.max_commits} mas antiguos")
        ns = run("git", "diff", "--numstat", f"{mb}..HEAD") or ""
        rows = []
        for l in ns.splitlines():
            p = l.split("\t")
            if len(p) == 3:
                ad = int(p[0]) if p[0].isdigit() else 0
                de = int(p[1]) if p[1].isdigit() else 0
                rows.append((ad + de, ad, de, p[2]))
        ta = sum(r[1] for r in rows)
        td = sum(r[2] for r in rows)
        print(f"\ncambiado vs base: {len(rows)} ficheros, +{ta} -{td}")
        for _, ad, de, path in sorted(rows, reverse=True)[:a.max_files]:
            print(f"  +{ad} -{de}  {path}")
        if len(rows) > a.max_files:
            print(f"  ... {len(rows) - a.max_files} ficheros mas (ordenados por tamano)")

    pr = None
    if branch and not branch.startswith("("):
        pr = run("gh", "pr", "list", "--head", branch, "--state", "all",
                 "--json", "number,state,title,url",
                 "--template", "{{range .}}#{{.number}} {{.state}} {{.title}} {{.url}}{{\"\\n\"}}{{end}}",
                 timeout=20)
    print("\nPR: " + (pr if pr else "ninguno o gh no disponible"))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
