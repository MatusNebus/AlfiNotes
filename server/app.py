from __future__ import annotations

import os
import re
import shutil
from datetime import datetime, timezone
from pathlib import Path
from typing import Annotated
from uuid import uuid4

from fastapi import Depends, FastAPI, File, Form, Header, HTTPException, Query, UploadFile
from fastapi.responses import PlainTextResponse
from pydantic import AliasChoices, BaseModel, Field


DEFAULT_WIKI_ROOT = "/home/alfi/assistant/wiki"
DEFAULT_UPLOAD_ROOT = "/home/alfi/uploads/alfinotes"
MAX_UPLOAD_BYTES = 25 * 1024 * 1024


class Settings(BaseModel):
    wiki_root: Path = Field(default_factory=lambda: Path(os.getenv("ALFINOTES_WIKI_ROOT", DEFAULT_WIKI_ROOT)))
    upload_root: Path = Field(default_factory=lambda: Path(os.getenv("ALFINOTES_UPLOAD_ROOT", DEFAULT_UPLOAD_ROOT)))
    bearer_token: str = Field(default_factory=lambda: os.getenv("ALFINOTES_TOKEN", "dev-token-change-me"))
    require_auth: bool = Field(default_factory=lambda: os.getenv("ALFINOTES_REQUIRE_AUTH", "1") != "0")


class NoteCapture(BaseModel):
    text: str = Field(min_length=1, max_length=20000)
    title: str | None = Field(default=None, max_length=200)
    source: str | None = Field(default="android", max_length=100)
    captured_at: datetime | None = None


class TaskCapture(BaseModel):
    text: str = Field(min_length=1, max_length=1000)
    source: str | None = Field(default="android", max_length=100)
    captured_at: datetime | None = None


class ShareCapture(BaseModel):
    text: str | None = Field(default=None, max_length=20000)
    url: str | None = Field(default=None, max_length=2000)
    mime_type: str | None = Field(default=None, validation_alias=AliasChoices("mime_type", "mimeType"), max_length=200)
    title: str | None = Field(default=None, max_length=200)
    source: str | None = Field(default="android-share", max_length=100)
    captured_at: datetime | None = None


class CaptureResult(BaseModel):
    ok: bool
    path: str


class FileList(BaseModel):
    files: list[str]


def get_settings() -> Settings:
    return Settings()


def require_auth(
    authorization: Annotated[str | None, Header()] = None,
    settings: Settings = Depends(get_settings),
) -> None:
    if not settings.require_auth:
        return
    expected = f"Bearer {settings.bearer_token}"
    if authorization != expected:
        raise HTTPException(status_code=401, detail="missing or invalid bearer token")


app = FastAPI(title="AlfiNotes Sync", version="0.1.0")


@app.get("/health", dependencies=[])
def health() -> dict[str, str]:
    return {"ok": "true"}


def now_utc() -> datetime:
    return datetime.now(timezone.utc)


def ensure_parent(path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)


def wiki_path(settings: Settings, relative: str) -> Path:
    root = settings.wiki_root.resolve()
    target = (root / relative).resolve()
    if target != root and root not in target.parents:
        raise HTTPException(status_code=400, detail="path escapes wiki root")
    return target


def relative_to_root(path: Path, root: Path) -> str:
    return path.resolve().relative_to(root.resolve()).as_posix()


def append_text(path: Path, text: str) -> None:
    ensure_parent(path)
    with path.open("a", encoding="utf-8") as handle:
        handle.write(text)


def markdown_time(value: datetime | None) -> str:
    timestamp = value or now_utc()
    if timestamp.tzinfo is None:
        timestamp = timestamp.replace(tzinfo=timezone.utc)
    return timestamp.astimezone(timezone.utc).isoformat(timespec="seconds")


def clean_line(value: str | None) -> str:
    if not value:
        return ""
    return re.sub(r"[\r\n]+", " ", value).strip()


def note_block(note: NoteCapture) -> str:
    title = clean_line(note.title) or "Untitled note"
    source = clean_line(note.source) or "android"
    return (
        f"\n\n## {title}\n\n"
        f"- captured_at: {markdown_time(note.captured_at)}\n"
        f"- source: {source}\n\n"
        f"{note.text.strip()}\n"
    )


def share_block(share: ShareCapture, uploaded_files: list[str] | None = None) -> str:
    title = clean_line(share.title) or "Shared item"
    source = clean_line(share.source) or "android-share"
    lines = [
        f"\n\n## {title}",
        "",
        f"- captured_at: {markdown_time(share.captured_at)}",
        f"- source: {source}",
    ]
    if share.mime_type:
        lines.append(f"- mime_type: {clean_line(share.mime_type)}")
    if share.url:
        lines.append(f"- url: {clean_line(share.url)}")
    for item in uploaded_files or []:
        lines.append(f"- file: {item}")
    lines.append("")
    if share.text:
        lines.append(share.text.strip())
    lines.append("")
    return "\n".join(lines)


def task_line(task: TaskCapture) -> str:
    source = clean_line(task.source) or "android"
    text = clean_line(task.text)
    return f"- [ ] {text} <!-- alfinotes captured_at={markdown_time(task.captured_at)} source={source} -->\n"


@app.get("/tasks")
def get_tasks(
    _auth: None = Depends(require_auth),
    settings: Settings = Depends(get_settings),
) -> dict[str, list[str]]:
    path = wiki_path(settings, "ulohy/README.md")
    if not path.exists():
        return {"tasks": []}
    tasks = []
    for line in path.read_text(encoding="utf-8").splitlines():
        stripped = line.strip()
        if stripped.startswith("- [ ]"):
            tasks.append(stripped)
    return {"tasks": tasks}


@app.post("/capture/note", response_model=CaptureResult)
def capture_note(
    note: NoteCapture,
    _auth: None = Depends(require_auth),
    settings: Settings = Depends(get_settings),
) -> CaptureResult:
    path = wiki_path(settings, "inbox/alfinotes.md")
    append_text(path, note_block(note))
    return CaptureResult(ok=True, path=relative_to_root(path, settings.wiki_root))


@app.post("/capture/task", response_model=CaptureResult)
def capture_task(
    task: TaskCapture,
    _auth: None = Depends(require_auth),
    settings: Settings = Depends(get_settings),
) -> CaptureResult:
    path = wiki_path(settings, "ulohy/README.md")
    if not path.exists():
        ensure_parent(path)
        path.write_text("# Úlohy\n\n## Active\n\n", encoding="utf-8")
    append_text(path, task_line(task))
    return CaptureResult(ok=True, path=relative_to_root(path, settings.wiki_root))


@app.post("/capture/share", response_model=CaptureResult)
def capture_share(
    share: ShareCapture,
    _auth: None = Depends(require_auth),
    settings: Settings = Depends(get_settings),
) -> CaptureResult:
    if not share.text and not share.url:
        raise HTTPException(status_code=400, detail="share must include text or url")
    path = wiki_path(settings, "inbox/alfinotes.md")
    append_text(path, share_block(share))
    return CaptureResult(ok=True, path=relative_to_root(path, settings.wiki_root))


@app.post("/capture/share-file", response_model=CaptureResult)
def capture_share_file(
    file: Annotated[UploadFile, File()],
    text: Annotated[str | None, Form()] = None,
    title: Annotated[str | None, Form()] = None,
    source: Annotated[str | None, Form()] = "android-share",
    _auth: None = Depends(require_auth),
    settings: Settings = Depends(get_settings),
) -> CaptureResult:
    date_dir = now_utc().date().isoformat()
    upload_dir = (settings.upload_root / date_dir).resolve()
    upload_root = settings.upload_root.resolve()
    if upload_root != upload_dir and upload_root not in upload_dir.parents:
        raise HTTPException(status_code=400, detail="upload path escapes upload root")
    upload_dir.mkdir(parents=True, exist_ok=True)

    original_name = Path(file.filename or "shared-file").name
    safe_name = re.sub(r"[^A-Za-z0-9._-]+", "_", original_name).strip("._") or "shared-file"
    target = upload_dir / f"{uuid4().hex}-{safe_name}"

    size = 0
    with target.open("wb") as handle:
        while chunk := file.file.read(1024 * 1024):
            size += len(chunk)
            if size > MAX_UPLOAD_BYTES:
                target.unlink(missing_ok=True)
                raise HTTPException(status_code=413, detail="file too large")
            handle.write(chunk)

    pointer = target.relative_to(upload_root).as_posix()
    share = ShareCapture(
        text=text,
        title=title or original_name,
        source=source,
        mime_type=file.content_type,
    )
    inbox = wiki_path(settings, "inbox/alfinotes.md")
    append_text(inbox, share_block(share, uploaded_files=[f"{settings.upload_root}/{pointer}"]))
    return CaptureResult(ok=True, path=relative_to_root(inbox, settings.wiki_root))


@app.get("/wiki/files", response_model=FileList)
def wiki_files(
    _auth: None = Depends(require_auth),
    settings: Settings = Depends(get_settings),
) -> FileList:
    root = settings.wiki_root.resolve()
    if not root.exists():
        return FileList(files=[])
    files = [
        path.relative_to(root).as_posix()
        for path in root.rglob("*.md")
        if path.is_file() and not any(part.startswith(".") for part in path.relative_to(root).parts)
    ]
    return FileList(files=sorted(files))


@app.get("/wiki/file", response_class=PlainTextResponse)
def wiki_file(
    path: Annotated[str, Query(min_length=1, max_length=500)],
    _auth: None = Depends(require_auth),
    settings: Settings = Depends(get_settings),
) -> str:
    if path.startswith("/") or "\x00" in path:
        raise HTTPException(status_code=400, detail="invalid path")
    target = wiki_path(settings, path)
    if target.suffix.lower() != ".md":
        raise HTTPException(status_code=400, detail="only markdown files are readable")
    if not target.exists() or not target.is_file():
        raise HTTPException(status_code=404, detail="file not found")
    return target.read_text(encoding="utf-8")
