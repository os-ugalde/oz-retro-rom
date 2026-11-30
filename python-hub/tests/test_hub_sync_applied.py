from __future__ import annotations

from contextlib import nullcontext
from pathlib import Path

from fastapi.testclient import TestClient

from app.main import create_app


def test_push_reports_applied_entity_ids(tmp_path: Path) -> None:
    roms = tmp_path / "roms"
    roms.mkdir()
    app = create_app(data_dir=tmp_path / "data", roms_dir_override=str(roms), enable_mdns=False)
    with nullcontext(TestClient(app)) as client:
        body = client.post(
            "/api/v1/sync",
            json={
                "deviceId": "phone",
                "changes": [
                    {"entityId": "snes:chrono", "favorite": True, "updatedAt": "2026-11-30T10:00:00Z"},
                    {"entityId": "", "favorite": True},
                    {"entityId": "gba:minish", "favorite": False, "updatedAt": "2026-11-30T10:00:01Z"},
                ],
            },
        ).json()
    assert body["applied"] == 2
    assert body["appliedIds"] == ["snes:chrono", "gba:minish"]
