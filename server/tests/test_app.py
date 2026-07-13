from pathlib import Path

from fastapi.testclient import TestClient

from server.app import Settings, app, get_settings


TOKEN = "test-token"


def client(tmp_path: Path) -> TestClient:
    wiki = tmp_path / "wiki"
    uploads = tmp_path / "uploads"
    wiki.mkdir(exist_ok=True)

    def override_settings() -> Settings:
        return Settings(
            wiki_root=wiki,
            upload_root=uploads,
            bearer_token=TOKEN,
            require_auth=True,
        )

    app.dependency_overrides[get_settings] = override_settings
    return TestClient(app)


def auth() -> dict[str, str]:
    return {"Authorization": f"Bearer {TOKEN}"}


def test_health_is_public(tmp_path: Path) -> None:
    response = client(tmp_path).get("/health")
    assert response.status_code == 200
    assert response.json() == {"ok": "true"}


def test_auth_required_for_data_endpoints(tmp_path: Path) -> None:
    response = client(tmp_path).get("/tasks")
    assert response.status_code == 401


def test_capture_note_appends_to_inbox(tmp_path: Path) -> None:
    test_client = client(tmp_path)
    response = test_client.post(
        "/capture/note",
        headers=auth(),
        json={"title": "Idea", "text": "Remember this.", "source": "pytest"},
    )
    assert response.status_code == 200
    assert response.json() == {"ok": True, "path": "inbox/alfinotes.md"}

    inbox = tmp_path / "wiki" / "inbox" / "alfinotes.md"
    text = inbox.read_text(encoding="utf-8")
    assert "## Idea" in text
    assert "Remember this." in text
    assert "source: pytest" in text


def test_capture_task_creates_fixture_tasks_file(tmp_path: Path) -> None:
    test_client = client(tmp_path)
    response = test_client.post(
        "/capture/task",
        headers=auth(),
        json={"text": "Buy milk", "source": "pytest"},
    )
    assert response.status_code == 200

    tasks_file = tmp_path / "wiki" / "ulohy" / "README.md"
    text = tasks_file.read_text(encoding="utf-8")
    assert "# Úlohy" in text
    assert "- [ ] Buy milk" in text

    task_response = test_client.get("/tasks", headers=auth())
    assert task_response.status_code == 200
    assert task_response.json()["tasks"][0].startswith("- [ ] Buy milk")


def test_share_file_uploads_and_writes_pointer(tmp_path: Path) -> None:
    test_client = client(tmp_path)
    response = test_client.post(
        "/capture/share-file",
        headers=auth(),
        data={"title": "Screenshot", "text": "Shared from browser"},
        files={"file": ("screen shot.png", b"fake-image", "image/png")},
    )
    assert response.status_code == 200

    uploaded = list((tmp_path / "uploads").rglob("*.png"))
    assert len(uploaded) == 1
    assert uploaded[0].read_bytes() == b"fake-image"

    inbox = (tmp_path / "wiki" / "inbox" / "alfinotes.md").read_text(encoding="utf-8")
    assert "Shared from browser" in inbox
    assert "file:" in inbox
    assert "screen_shot.png" in inbox


def test_capture_share_accepts_android_mime_type_field(tmp_path: Path) -> None:
    test_client = client(tmp_path)
    response = test_client.post(
        "/capture/share",
        headers=auth(),
        json={
            "title": "Shared URL",
            "text": "Look at this",
            "url": "https://example.test/item",
            "mimeType": "text/plain",
        },
    )
    assert response.status_code == 200

    inbox = (tmp_path / "wiki" / "inbox" / "alfinotes.md").read_text(encoding="utf-8")
    assert "## Shared URL" in inbox
    assert "mime_type: text/plain" in inbox
    assert "https://example.test/item" in inbox


def test_wiki_file_blocks_traversal(tmp_path: Path) -> None:
    test_client = client(tmp_path)
    response = test_client.get("/wiki/file", headers=auth(), params={"path": "../secret.md"})
    assert response.status_code == 400


def test_wiki_file_reads_markdown_only(tmp_path: Path) -> None:
    (tmp_path / "wiki").mkdir()
    wiki_file = tmp_path / "wiki" / "notes.md"
    wiki_file.write_text("# Notes\n", encoding="utf-8")
    (tmp_path / "wiki" / "data.json").write_text("{}", encoding="utf-8")

    test_client = client(tmp_path)
    files = test_client.get("/wiki/files", headers=auth())
    assert files.status_code == 200
    assert files.json() == {"files": ["notes.md"]}

    read = test_client.get("/wiki/file", headers=auth(), params={"path": "notes.md"})
    assert read.status_code == 200
    assert read.text == "# Notes\n"

    rejected = test_client.get("/wiki/file", headers=auth(), params={"path": "data.json"})
    assert rejected.status_code == 400
