# AlfiNotes

AlfiNotes is a small Android notes/tasks capture app plus a FastAPI sync server for a Markdown-first personal AI assistant.

The design is intentionally cheap and deterministic: the app and backend do **not** call an LLM. They capture raw notes/tasks/share metadata and append them to Markdown files that an assistant can process later.

## Features

- Native Android app in Kotlin + Jetpack Compose.
- Dark UI with cyan accent.
- Local Room database and offline outbox.
- Tasks, notes, and Android share target.
- Manual and opportunistic sync.
- Settings screen for backend URL and bearer token.
- FastAPI backend with append-only Markdown writes.
- Read-only Markdown wiki browser endpoints.
- No delete endpoints.

## Repository layout

```text
android/   Android app: Kotlin, Compose, Room, Retrofit, OkHttp
server/    FastAPI sync backend and pytest tests
docs/      deployment notes
```

## Backend quick start

```bash
cd server
python3 -m venv .venv
. .venv/bin/activate
pip install -r requirements.txt
export ALFINOTES_TOKEN='change-this-long-random-token'
export ALFINOTES_WIKI_ROOT='/home/alfi/assistant/wiki'
export ALFINOTES_UPLOAD_ROOT='/home/alfi/uploads/alfinotes'
uvicorn app:app --host 127.0.0.1 --port 8000
```

Endpoints:

- `GET /health`
- `GET /tasks`
- `POST /capture/note`
- `POST /capture/task`
- `POST /capture/share`
- `POST /capture/share-file`
- `GET /wiki/files`
- `GET /wiki/file?path=...`

All data endpoints require:

```text
Authorization: Bearer <ALFINOTES_TOKEN>
```

## Android quick start

Open `android/` in Android Studio or build with a configured Android SDK + Gradle.

Default development values in `android/app/build.gradle.kts` are safe placeholders:

```text
ALFINOTES_BASE_URL = http://10.0.2.2:8000/
ALFINOTES_TOKEN = dev-token-change-me
```

For a real phone, paste the real backend URL and token in the app Settings screen.

## Security model

- Keep the backend private by default.
- Prefer localhost, VPN, Tailscale, WireGuard, or another trusted tunnel over a raw public port.
- Do not commit `.env`, real tokens, keystores, or generated APKs.
- Incoming captures are append-only Markdown.
- File uploads are capped and constrained to the configured upload root.

See [`SECURITY.md`](SECURITY.md) and [`docs/deployment.md`](docs/deployment.md).
