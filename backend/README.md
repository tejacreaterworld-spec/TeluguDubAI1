# TeluguDub AI backend

The Android client is wired to this API contract. The AI media pipeline is deliberately a provider adapter: connect services you are licensed to use for speech recognition, speaker diarization, Telugu translation, voice generation, source-audio separation/mixing, and video muxing.

## Required endpoints

- `POST /jobs/upload` multipart fields: `video`, `target_language=te`, `voice_style=anime_cinematic`
- `POST /jobs/url` JSON: `{ "url": "...", "target_language": "te", "voice_style": "anime_cinematic" }`
- `GET /jobs/{job_id}` returns status/progress/output_url

## Suggested processing stages

1. Validate file type, size, URL host, and user rights. Do not fetch arbitrary private-network URLs (SSRF protection).
2. Extract audio with FFmpeg.
3. Speech-to-text with word/segment timestamps.
4. Speaker diarization and voice assignment.
5. Translate each segment to natural Telugu while preserving meaning and timing.
6. Generate Telugu speech using licensed voices; use distinct voices per speaker.
7. Mix dubbed speech with permitted background/music stem; align timings.
8. Mux video + Telugu audio + optional subtitles.
9. Store output securely and return a time-limited download URL.

## Security and deployment

Keep AI provider keys on the server, never in the Android app. Use HTTPS in production, authentication, upload limits, malware scanning, signed URLs, job cleanup, rate limits, and copyright/permission checks. The Android app's emulator URL is `http://10.0.2.2:8000/`; for a physical phone configure your computer's LAN IP or deployed HTTPS URL.
