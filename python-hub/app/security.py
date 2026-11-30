"""LAN security for OZ PC Hub: pairing token (X-Oz-Token) and secret redaction.

The Hub keeps listening on 0.0.0.0 so Android can discover and reach it over LAN:
- Loopback requests (this PC's desktop web UI) are trusted.
- Non-loopback LAN requests to /api/* and /oz/* must include X-Oz-Token.
- API keys, IA credentials and cookies are never returned in clear text by /api/v1/settings.
"""
from __future__ import annotations

import hmac
import os
import secrets
from pathlib import Path
from typing import Any, Callable, Mapping

from fastapi import Request
from fastapi.responses import JSONResponse

TOKEN_HEADER = "X-Oz-Token"
TOKEN_FILENAME = "hub_pairing_token.txt"
SECRET_MASK = "********"
SECRET_SETTING_KEYS: tuple[str, ...] = (
    "steamgriddb_api_key",
    "ia_access_key",
    "ia_secret_key",
    "ia_cookie",
    "ai_api_key",
)
PROTECTED_PREFIXES: tuple[str, ...] = ("/api/", "/oz/")
# Unambiguous characters (no 0/O or 1/I/L) for easy typing on a phone.
_TOKEN_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
_LOOPBACK_HOSTS = {"127.0.0.1", "::1", "localhost", "testclient"}


def generate_pairing_token() -> str:
    raw = "".join(secrets.choice(_TOKEN_ALPHABET) for _ in range(12))
    return f"{raw[:4]}-{raw[4:8]}-{raw[8:]}"


def normalize_token(value: str | None) -> str:
    return "".join(ch for ch in (value or "").upper() if ch.isalnum())


def load_or_create_pairing_token(data_dir: Path) -> str:
    env_token = (os.environ.get("OZ_HUB_TOKEN") or "").strip()
    if env_token:
        return env_token
    path = data_dir / TOKEN_FILENAME
    try:
        existing = path.read_text(encoding="utf-8").strip()
        if existing:
            return existing
    except OSError:
        pass
    token = generate_pairing_token()
    data_dir.mkdir(parents=True, exist_ok=True)
    path.write_text(token + "\n", encoding="utf-8")
    return token


def token_required() -> bool:
    return os.environ.get("OZ_HUB_REQUIRE_TOKEN", "1").strip() != "0"


def is_loopback_client(request: Request) -> bool:
    host = (request.client.host if request.client else "") or ""
    host = host.strip().lower()
    if host.startswith("::ffff:"):
        host = host[len("::ffff:"):]
    return host in _LOOPBACK_HOSTS or host.startswith("127.")


def token_matches(expected: str, provided: str | None) -> bool:
    a = normalize_token(expected)
    b = normalize_token(provided)
    if not a or not b:
        return False
    return hmac.compare_digest(a.encode("ascii", "ignore"), b.encode("ascii", "ignore"))


def build_token_middleware(get_token: Callable[[], str]):
    async def pairing_token_middleware(request: Request, call_next):
        path = request.url.path
        if (
            token_required()
            and path.startswith(PROTECTED_PREFIXES)
            and not is_loopback_client(request)
            and not token_matches(get_token(), request.headers.get(TOKEN_HEADER))
        ):
            return JSONResponse(
                status_code=401,
                content={
                    "detail": (
                        "Falta el código de emparejamiento del Hub. "
                        "Cópialo desde la web del Hub en este PC (Ajustes) y pégalo en OZ."
                    ),
                    "code": "pairing_required",
                },
            )
        return await call_next(request)

    return pairing_token_middleware


def redact_settings(settings: Mapping[str, Any]) -> dict[str, Any]:
    out = dict(settings)
    configured: dict[str, bool] = {}
    for key in SECRET_SETTING_KEYS:
        has_value = bool(str(out.get(key) or "").strip())
        configured[key] = has_value
        if key in out:
            out[key] = SECRET_MASK if has_value else ""
    out["secrets_configured"] = configured
    return out


def drop_masked_secrets(updates: Mapping[str, Any]) -> dict[str, Any]:
    """Ignore secret fields still holding the mask so form saves never wipe stored keys."""
    return {
        k: v
        for k, v in updates.items()
        if not (k in SECRET_SETTING_KEYS and isinstance(v, str) and v.strip() == SECRET_MASK)
    }


def resolve_masked(value: str | None, stored: str | None) -> str:
    """Substitute stored secret when a Test button submits the redacted mask."""
    if (value or "").strip() == SECRET_MASK:
        return str(stored or "")
    return value or ""
