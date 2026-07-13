#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export ALFINOTES_WIKI_ROOT="${ALFINOTES_WIKI_ROOT:-/home/alfi/assistant/wiki}"
export ALFINOTES_UPLOAD_ROOT="${ALFINOTES_UPLOAD_ROOT:-/home/alfi/uploads/alfinotes}"
export ALFINOTES_TOKEN="${ALFINOTES_TOKEN:?set ALFINOTES_TOKEN}"
export ALFINOTES_REQUIRE_AUTH="${ALFINOTES_REQUIRE_AUTH:-1}"
exec .venv/bin/uvicorn app:app --host "${ALFINOTES_HOST:-127.0.0.1}" --port "${ALFINOTES_PORT:-8787}"
