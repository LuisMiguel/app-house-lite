#!/usr/bin/env python3
"""Prueba de humo HTTP contra el despliegue Docker de app-house (HIST-034).

Comprueba sin seguir redirecciones:
  1. GET /login -> 200 text/html con <app-root>, assets referenciados 200,
     cabeceras de seguridad presentes, index.html sin cache y asset con hash
     con cache larga.
  2. GET /api/v1/ping -> 200 con status=ok.
  3. GET /oauth2/authorization/google -> 302 a https://accounts.google.com/...
     con redirect_uri=<base>/login/oauth2/code/google (confianza en
     X-Forwarded-*) y cookie de sesion JSESSIONID HttpOnly; SameSite=Lax.
  4. POST /api/v1/auth/logout con las cookies/sesion obtenidas pero sin
     X-XSRF-TOKEN -> 403 CSRF_TOKEN_INVALID; con la cabecera correcta ya no es
     403 de CSRF (p. ej. 401 sin autenticar).

Uso:
  python3 scripts/smoke-compose.py --base-url http://127.0.0.1:8082
  SMOKE_BASE_URL=http://127.0.0.1:8082 python3 scripts/smoke-compose.py

Solo biblioteca estandar de Python 3, sin secretos. No imprime valores de
cookies ni tokens. Codigo de salida 0 solo si todas las comprobaciones pasan.
"""
import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request

DEFAULT_TIMEOUT = 10
ASSET_RE = re.compile(r'^(?:main|styles|chunk)-[A-Za-z0-9_-]+\.(?:js|css)$')
REF_RE = re.compile(r'(?:src|href)="([^"]+)"')
COOKIE_RE = re.compile(r"^\s*([^=;\s]+)=([^;]*)")
EXPECTED_CSP = [
    "default-src 'self'",
    "script-src 'self'",
    "style-src 'self' 'unsafe-inline'",
    "img-src 'self' data:",
    "font-src 'self'",
    "connect-src 'self'",
    "object-src 'none'",
    "base-uri 'self'",
    "form-action 'self'",
    "frame-ancestors 'none'",
]


class NoRedirect(urllib.request.HTTPRedirectHandler):
    """No sigue redirecciones: devuelve la respuesta 3xx tal cual."""

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


OPENER = urllib.request.build_opener(NoRedirect)


def http_request(method, url, headers=None, body=None, timeout=DEFAULT_TIMEOUT):
    req = urllib.request.Request(
        url, data=body, headers=headers or {}, method=method
    )
    try:
        with OPENER.open(req, timeout=timeout) as resp:
            return resp.status, resp.headers, resp.read()
    except urllib.error.HTTPError as exc:
        try:
            payload = exc.read()
        except Exception:
            payload = b""
        return exc.code, exc.headers, payload


def collect_cookies(headers, store):
    for raw in headers.get_all("Set-Cookie") or []:
        match = COOKIE_RE.match(raw)
        if match:
            store[match.group(1)] = match.group(2)


def header_map(headers):
    return {k.lower(): v for k, v in headers.items()}


def json_code(body):
    try:
        data = json.loads(body.decode("utf-8", errors="replace"))
    except ValueError:
        return None
    if isinstance(data, dict):
        return data.get("code")
    return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--base-url",
        default=os.environ.get("SMOKE_BASE_URL", "http://127.0.0.1:8082"),
        help="URL base del despliegue (o variable SMOKE_BASE_URL)",
    )
    parser.add_argument(
        "--timeout",
        type=float,
        default=DEFAULT_TIMEOUT,
        help="Timeout por peticion en segundos (por defecto 10)",
    )
    args = parser.parse_args()

    base = args.base_url.rstrip("/")
    parsed_base = urllib.parse.urlparse(base)
    if parsed_base.scheme not in ("http", "https") or not parsed_base.netloc:
        print(f"[FALLO] URL base invalida: {base}")
        return 2
    timeout = args.timeout
    expected_redirect_uri = base + "/login/oauth2/code/google"
    failures = []
    cookies = {}

    def check(ok, label, detail=""):
        suffix = f" ({detail})" if detail else ""
        if ok:
            print(f"[OK]    {label}{suffix}")
        else:
            print(f"[FALLO] {label}{suffix}")
            failures.append(label)

    # 1. Pantalla de login servida por Nginx (fallback SPA), assets y cabeceras.
    try:
        status, headers, body = http_request("GET", base + "/login", timeout=timeout)
        collect_cookies(headers, cookies)
        hmap = header_map(headers)
        html = body.decode("utf-8", errors="replace")
        ctype = hmap.get("content-type", "")
        check(status == 200, "GET /login responde 200", f"status={status}")
        check(
            ctype.lower().startswith("text/html"),
            "GET /login Content-Type text/html",
            f"Content-Type={ctype}",
        )
        check("<app-root" in html, "GET /login contiene <app-root>")

        csp = hmap.get("content-security-policy", "")
        check(bool(csp), "Content-Security-Policy presente")
        for directive in EXPECTED_CSP:
            check(directive in csp, f"CSP incluye {directive}")
        check("unsafe-eval" not in csp, "CSP sin unsafe-eval")
        check(
            "script-src 'self' 'unsafe-inline'" not in csp,
            "CSP no permite scripts inline",
        )
        check(
            hmap.get("x-content-type-options", "").lower() == "nosniff",
            "X-Content-Type-Options nosniff",
        )
        check(
            hmap.get("referrer-policy", "").lower()
            == "strict-origin-when-cross-origin",
            "Referrer-Policy strict-origin-when-cross-origin",
        )
        check(
            hmap.get("x-frame-options", "").upper() == "DENY",
            "X-Frame-Options DENY",
        )
        hsts = hmap.get("strict-transport-security", "")
        if parsed_base.scheme == "https":
            check(bool(hsts), "HSTS presente con protocolo efectivo https")
        else:
            check(not hsts, "HSTS ausente en HTTP plano")
        check(
            "no-store" in hmap.get("cache-control", "").lower(),
            "index.html sin cache (Cache-Control no-store)",
        )

        refs = []
        for ref in REF_RE.findall(html):
            if ref.startswith(("http://", "https://", "//", "data:", "#")):
                continue
            clean = ref.split("?", 1)[0].lstrip("/")
            if ASSET_RE.match(clean) and clean not in refs:
                refs.append(clean)
        has_main = any(r.startswith("main-") and r.endswith(".js") for r in refs)
        has_styles = any(r.startswith("styles-") and r.endswith(".css") for r in refs)
        check(has_main, "index.html referencia main-*.js")
        check(has_styles, "index.html referencia styles-*.css")
        for asset in refs:
            astatus, aheaders, _ = http_request(
                "GET", base + "/" + asset, timeout=timeout
            )
            check(astatus == 200, f"asset {asset} responde 200", f"status={astatus}")
            if asset == refs[0]:
                cache = header_map(aheaders).get("cache-control", "").lower()
                check(
                    "max-age=31536000" in cache and "immutable" in cache,
                    "asset con hash con cache larga e inmutable",
                    f"Cache-Control={cache}",
                )
    except Exception as exc:  # noqa: BLE001 - resumen sin datos sensibles
        check(False, "comprobacion de /login y assets", type(exc).__name__)

    # 2. Ping a traves de Nginx.
    try:
        status, headers, body = http_request(
            "GET", base + "/api/v1/ping", timeout=timeout
        )
        collect_cookies(headers, cookies)
        check(
            status == 200,
            "GET /api/v1/ping por Nginx responde 200",
            f"status={status}",
        )
        try:
            payload = json.loads(body.decode("utf-8", errors="replace"))
        except ValueError:
            payload = {}
        check(
            isinstance(payload, dict) and payload.get("status") == "ok",
            "GET /api/v1/ping devuelve status=ok",
        )
    except Exception as exc:  # noqa: BLE001
        check(False, "comprobacion de /api/v1/ping", type(exc).__name__)

    # 3. Redireccion a Google con redirect_uri publico y cookie de sesion.
    try:
        status, headers, body = http_request(
            "GET", base + "/oauth2/authorization/google", timeout=timeout
        )
        collect_cookies(headers, cookies)
        hmap = header_map(headers)
        check(
            status == 302,
            "GET /oauth2/authorization/google responde 302",
            f"status={status}",
        )
        location = hmap.get("location", "")
        parsed = urllib.parse.urlparse(location)
        check(
            parsed.scheme == "https" and parsed.netloc == "accounts.google.com",
            "redireccion a https://accounts.google.com/...",
            f"destino={parsed.scheme}://{parsed.netloc}{parsed.path}",
        )
        query = urllib.parse.parse_qs(parsed.query)
        redirect_uri = query.get("redirect_uri", [""])[0]
        check(
            redirect_uri == expected_redirect_uri,
            "redirect_uri coincide con el origen publico",
            f"esperado={expected_redirect_uri}",
        )
        session_cookie = None
        for raw in headers.get_all("Set-Cookie") or []:
            if raw.strip().startswith("JSESSIONID="):
                session_cookie = raw
                break
        check(session_cookie is not None, "Set-Cookie JSESSIONID presente")
        if session_cookie is not None:
            attrs = [part.strip().lower() for part in session_cookie.split(";")[1:]]
            check("httponly" in attrs, "JSESSIONID con HttpOnly")
            check("samesite=lax" in attrs, "JSESSIONID con SameSite=Lax")
    except Exception as exc:  # noqa: BLE001
        check(False, "comprobacion de OAuth2", type(exc).__name__)

    # 4. CSRF obligatorio en POST /api/v1/auth/logout.
    try:
        cookie_header = "; ".join(f"{k}={v}" for k, v in cookies.items())
        base_headers = {"Accept": "application/json"}
        if cookie_header:
            base_headers["Cookie"] = cookie_header
        status, headers, body = http_request(
            "POST",
            base + "/api/v1/auth/logout",
            headers=base_headers,
            body=b"",
            timeout=timeout,
        )
        check(
            status == 403,
            "POST logout sin X-XSRF-TOKEN responde 403",
            f"status={status}",
        )
        check(
            json_code(body) == "CSRF_TOKEN_INVALID",
            "POST logout sin X-XSRF-TOKEN devuelve CSRF_TOKEN_INVALID",
        )

        xsrf_token = cookies.get("XSRF-TOKEN")
        check(
            xsrf_token is not None,
            "cookie XSRF-TOKEN disponible para probar CSRF valido",
        )
        if xsrf_token is not None:
            valid_headers = dict(base_headers)
            valid_headers["X-XSRF-TOKEN"] = xsrf_token
            status2, headers2, body2 = http_request(
                "POST",
                base + "/api/v1/auth/logout",
                headers=valid_headers,
                body=b"",
                timeout=timeout,
            )
            code2 = json_code(body2)
            check(
                not (status2 == 403 and code2 == "CSRF_TOKEN_INVALID"),
                "POST logout con X-XSRF-TOKEN valido no falla por CSRF",
                f"status={status2}",
            )
            check(
                status2 != 403,
                "POST logout con X-XSRF-TOKEN valido no devuelve 403",
                f"status={status2}",
            )
    except Exception as exc:  # noqa: BLE001
        check(False, "comprobacion de CSRF", type(exc).__name__)

    if failures:
        print(f"Resultado: {len(failures)} comprobacion(es) fallida(s)")
        return 1
    print("Resultado: todas las comprobaciones pasaron")
    return 0


if __name__ == "__main__":
    sys.exit(main())
