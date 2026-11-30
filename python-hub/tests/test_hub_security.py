from __future__ import annotations

from contextlib import nullcontext
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.main import create_app
from app.security import SECRET_MASK, TOKEN_HEADER, generate_pairing_token, token_matches

LAN_CLIENT = ("192.168.100.50", 54321)


@pytest.fixture()
def app(tmp_path: Path, monkeypatch: pytest.MonkeyPatch):
    monkeypatch.delenv("OZ_HUB_TOKEN", raising=False)
    monkeypatch.delenv("OZ_HUB_REQUIRE_TOKEN", raising=False)
    roms = tmp_path / "roms"
    roms.mkdir()
    return create_app(data_dir=tmp_path / "data", roms_dir_override=str(roms), enable_mdns=False)


def _store_secrets(app) -> None:
    with nullcontext(TestClient(app)) as local:
        r = local.put(
            "/api/v1/settings",
            json={
                "steamgriddb_api_key": "sgdb-REAL",
                "ia_access_key": "ia-access-REAL",
                "ia_secret_key": "ia-secret-REAL",
                "ia_cookie": "cookie-REAL",
                "ai_api_key": "ai-REAL",
            },
        )
        assert r.status_code == 200


def test_lan_client_without_token_gets_401(app) -> None:
    with nullcontext(TestClient(app, client=LAN_CLIENT)) as lan:
        for path in ("/api/v1/settings", "/api/v1/library", "/api/v1/sync?since=0", "/api/v1/covers/demo.webp"):
            r = lan.get(path)
            assert r.status_code == 401, path
            assert r.json()["code"] == "pairing_required"
        assert lan.put("/api/v1/settings", json={"roms_dir": "C:/x"}).status_code == 401
        assert lan.get("/api/v1/settings", headers={TOKEN_HEADER: "WRONG-CODE-0000"}).status_code == 401


def test_lan_client_with_token_is_accepted_and_health_stays_open(app) -> None:
    token = app.state.pairing_token
    with nullcontext(TestClient(app, client=LAN_CLIENT)) as lan:
        assert lan.get("/health").status_code == 200
        assert lan.get("/api/v1/library", headers={TOKEN_HEADER: token}).status_code == 200
        # Case-insensitive and dash-insensitive matching.
        relaxed = token.replace("-", "").lower()
        assert lan.get("/api/v1/library", headers={TOKEN_HEADER: relaxed}).status_code == 200


def test_pairing_code_is_only_shown_on_this_pc(app) -> None:
    token = app.state.pairing_token
    with nullcontext(TestClient(app)) as local:
        body = local.get("/api/v1/pairing").json()
        assert body["token"] == token and body["header"] == TOKEN_HEADER
    with nullcontext(TestClient(app, client=LAN_CLIENT)) as lan:
        assert lan.get("/api/v1/pairing", headers={TOKEN_HEADER: token}).status_code == 403


def test_settings_never_return_secrets_in_clear(app) -> None:
    _store_secrets(app)
    token = app.state.pairing_token
    with nullcontext(TestClient(app, client=LAN_CLIENT)) as lan:
        text = lan.get("/api/v1/settings", headers={TOKEN_HEADER: token}).text
    with nullcontext(TestClient(app)) as local:
        local_text = local.get("/api/v1/settings").text
        body = local.get("/api/v1/settings").json()
    for leaked in ("sgdb-REAL", "ia-access-REAL", "ia-secret-REAL", "cookie-REAL", "ai-REAL"):
        assert leaked not in text
        assert leaked not in local_text
    assert body["ia_secret_key"] == SECRET_MASK
    assert body["secrets_configured"] == {
        "steamgriddb_api_key": True,
        "ia_access_key": True,
        "ia_secret_key": True,
        "ia_cookie": True,
        "ai_api_key": True,
    }


def test_saving_the_mask_back_keeps_the_stored_secret(app) -> None:
    _store_secrets(app)
    with nullcontext(TestClient(app)) as local:
        form = local.get("/api/v1/settings").json()
        r = local.put(
            "/api/v1/settings",
            json={
                "steamgriddb_api_key": form["steamgriddb_api_key"],
                "ia_secret_key": form["ia_secret_key"],
            },
        )
        assert r.status_code == 200
    stored = app.state.db.get_settings()
    assert stored["steamgriddb_api_key"] == "sgdb-REAL"
    assert stored["ia_secret_key"] == "ia-secret-REAL"


def test_token_can_be_disabled_explicitly(app, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("OZ_HUB_REQUIRE_TOKEN", "0")
    with nullcontext(TestClient(app, client=LAN_CLIENT)) as lan:
        assert lan.get("/api/v1/library").status_code == 200


def test_pairing_token_persists_across_restarts(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.delenv("OZ_HUB_TOKEN", raising=False)
    first = create_app(data_dir=tmp_path / "data", enable_mdns=False).state.pairing_token
    second = create_app(data_dir=tmp_path / "data", enable_mdns=False).state.pairing_token
    assert first == second


def test_generated_token_shape_and_compare() -> None:
    token = generate_pairing_token()
    assert len(token) == 14 and token.count("-") == 2
    assert token_matches(token, token.lower())
    assert not token_matches(token, "")
    assert not token_matches("", "")
