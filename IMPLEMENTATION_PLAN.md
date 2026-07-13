# AlfiNotes Remaining Plan

1. Backend local trial
   - Create a private token in `ALFINOTES_TOKEN`.
   - Run `uvicorn app:app --host 127.0.0.1 --port 8000` from `server/`.
   - Test with curl against a temporary wiki root before pointing at the real wiki.

2. Android build
   - Open `android/` in Android Studio.
   - Let Android Studio create or use a local Gradle wrapper.
   - Replace `ALFINOTES_BASE_URL` and `ALFINOTES_TOKEN` in `android/app/build.gradle.kts`.
   - Build a debug APK.

3. Phone connectivity
   - Keep the backend private.
   - Use a trusted local network, VPN, adb reverse, or another explicitly approved private path.
   - Do not expose the FastAPI service publicly without TLS, stronger token handling, and rate limits.

4. MVP polish
   - Add WorkManager for periodic sync when network is available.
   - Implement Android multipart upload by resolving `content://` URIs through `ContentResolver`.
   - Add a simple read-only wiki browser screen backed by `/wiki/files` and `/wiki/file`.
   - Add settings UI for server URL and token instead of compile-time constants.
   - Add better local task completion/editing if Matúš needs it.

5. Alfi workflow
   - Keep incoming raw captures in `wiki/inbox/alfinotes.md`.
   - Let Alfi process the inbox only on explicit request or scheduled low-frequency review.
   - Avoid reindexing or agent runs per note.
