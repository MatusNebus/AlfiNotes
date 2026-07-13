# Deployment notes

## Backend

```bash
cd server
python3 -m venv .venv
. .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
# edit ALFINOTES_TOKEN before running
set -a; . ./.env; set +a
uvicorn app:app --host 127.0.0.1 --port 8000
```

## Android

Open `android/` in Android Studio or use a local Gradle installation with Android SDK configured.

The default emulator URL is:

```text
http://10.0.2.2:8000/
```

For a real phone, use a private network path and paste the backend URL/token in the app Settings screen.
