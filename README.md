# TeluguDub AI — Android Studio project

A Kotlin + Jetpack Compose Android starter for Telugu anime-style episode dubbing. Supports selecting a local video and submitting a supported video URL to a backend.

## Open in Android Studio
1. Extract this ZIP.
2. Android Studio → Open → select the `TeluguDubAI` folder.
3. Install/use JDK 17 and allow Gradle sync.
4. Run on an emulator or Android phone.

## Connect the backend
- Start the backend scaffold in `backend/` (see below).
- Emulator: app default `http://10.0.2.2:8000/`.
- Physical phone: open Settings in the app and enter your computer's LAN IP, e.g. `http://192.168.x.x:8000/`.
- For real deployment use HTTPS and authentication.

Backend setup:
```bash
cd backend
python -m venv .venv
# activate the environment
pip install -r requirements.txt
uvicorn main:app --host 0.0.0.0 --port 8000
```

## Important: what is and isn't implemented
The Android app UI, local file picker, URL submission, multipart upload, and API request models are implemented. The included FastAPI server is an API-contract scaffold: it accepts jobs but does **not** yet transcribe, translate, synthesize voices, or render a finished episode. Those steps need integration with licensed speech-to-text, Telugu translation, speaker diarization, Telugu TTS/voice providers, FFmpeg processing, and storage. No AI provider credentials are embedded in the app. This avoids pretending a dubbed video has been generated when it has not.

Use only content you own or have permission to process. A URL is not automatically downloadable; the backend must support that source legally and technically.
