# Minimal API contract scaffold
from fastapi import FastAPI, UploadFile, File, Form, HTTPException, BackgroundTasks
from fastapi.responses import FileResponse
from pydantic import BaseModel, HttpUrl
from uuid import uuid4
from pathlib import Path
import shutil

import subprocess
import numpy as np
import soundfile as sf
import sherpa_onnx


app = FastAPI(title="TeluguDub AI API")
DATA = Path("uploads")
DATA.mkdir(exist_ok=True)
JOBS = {}
DUB_PROGRESS = {}


# Speaker diarization model (loaded only when first needed)
diarizer = None

def get_diarizer():
    global diarizer

    if diarizer is None:
        model_dir = Path(__file__).resolve().parent.parent / "models" / "speaker-diarization"

        config = sherpa_onnx.OfflineSpeakerDiarizationConfig(
            segmentation=sherpa_onnx.OfflineSpeakerSegmentationModelConfig(
                pyannote=sherpa_onnx.OfflineSpeakerSegmentationPyannoteModelConfig(
                    model=str(model_dir / "sherpa-onnx-pyannote-segmentation-3-0" / "model.int8.onnx"),
                    window_shift_ratio=0.1
                )
            ),
            embedding=sherpa_onnx.SpeakerEmbeddingExtractorConfig(
                model=str(model_dir / "speaker-embedding.onnx")
            ),
            clustering=sherpa_onnx.FastClusteringConfig(
                num_clusters=-1,
                threshold=0.5
            ),
            min_duration_on=0.3,
            min_duration_off=0.5
        )

        if not config.validate():
            raise RuntimeError("Speaker diarization configuration is invalid")

        diarizer = sherpa_onnx.OfflineSpeakerDiarization(config)

    return diarizer

def assign_speaker_voices(speaker_segments):
    voice_order = [
        "satvik", "ahana", "anirban", "charvi",
        "nakul", "vaidehi", "vasant", "malini",
        "siddhant", "jahnavi"
    ]
    speaker_ids = sorted({
        segment.speaker for segment in speaker_segments
    })
    return {
        speaker_id: voice_order[index % len(voice_order)]
        for index, speaker_id in enumerate(speaker_ids)
    }



def match_speaker(start, end, speaker_segments, max_gap=1.3):
    best_speaker = None
    best_overlap = 0.0
    nearest_distance = float("inf")
    nearest_speaker = None

    for item in speaker_segments:
        overlap = max(
            0.0,
            min(end, item.end) - max(start, item.start)
        )

        if overlap > best_overlap:
            best_overlap = overlap
            best_speaker = item.speaker

        distance = max(item.start - end, start - item.end, 0.0)
        if distance < nearest_distance:
            nearest_distance = distance
            nearest_speaker = item.speaker

    if best_overlap > 0:
        return best_speaker

    if nearest_distance <= max_gap:
        return nearest_speaker

    return None


def detect_speakers(audio_path):
    wav_path = DATA / f"{uuid4()}_diarization.wav"

    try:
        subprocess.run(
            [
                "ffmpeg", "-y", "-i", str(audio_path),
                "-vn", "-ac", "1", "-ar", "16000",
                "-c:a", "pcm_s16le", str(wav_path)
            ],
            check=True,
            capture_output=True,
            text=True
        )

        samples, sample_rate = sf.read(wav_path, dtype="float32")
        samples = np.asarray(samples).reshape(-1)

        if sample_rate != 16000:
            raise RuntimeError("Diarization audio must be 16000 Hz")

        result = get_diarizer().process(samples)
        return result.sort_by_start_time()

    finally:
        if wav_path.exists():
            wav_path.unlink()


class UrlJob(BaseModel):
    url: HttpUrl
    target_language: str = "te"
    voice_style: str = "anime_cinematic"
    voice: str = "ahana"

@app.post("/jobs/upload")
async def upload_job(
    video: UploadFile = File(...),
    target_language: str = Form("te"),
    voice_style: str = Form("anime_cinematic"),
    voice: str = Form("ahana")
):
    allowed = {".mp4", ".mkv", ".webm", ".mov", ".avi", ".3gp", ".m4v"}
    suffix = Path(video.filename or "").suffix.lower()
    if not (video.content_type or "").startswith("video/") and suffix not in allowed:
        raise HTTPException(415, "Please upload a supported video file.")
    job_id = str(uuid4())
    suffix = Path(video.filename or "episode.mp4").suffix[:12]
    destination = DATA / f"{job_id}{suffix}"
    with destination.open("wb") as out:
        shutil.copyfileobj(video.file, out)
    JOBS[job_id] = {
        "job_id": job_id, "status": "needs_pipeline", "progress": 0,
        "message": "Upload received. Configure the AI dubbing worker to process this job.",
        "source_file": str(destination), "target_language": target_language,
        "voice_style": voice_style, "voice": voice, "output_url": None
    }
    return {"job_id": job_id, "status": "needs_pipeline", "message": JOBS[job_id]["message"]}

@app.post("/jobs/url")
async def url_job(body: UrlJob):
    # TODO: Fetch only allowlisted public video sources; validate redirects, size and content type.
    job_id = str(uuid4())
    JOBS[job_id] = {
        "job_id": job_id, "status": "needs_pipeline", "progress": 0,
        "message": "URL received. Add a safe, source-specific importer and AI worker.",
        "source_url": str(body.url), "target_language": body.target_language,
        "voice_style": body.voice_style, "voice": body.voice, "output_url": None
    }
    return {"job_id": job_id, "status": "needs_pipeline", "message": JOBS[job_id]["message"]}

@app.get("/jobs/{job_id}")
async def get_job(job_id: str):
    if job_id not in JOBS:
        raise HTTPException(404, "Job not found")
    job = JOBS[job_id]
    return {k: job.get(k) for k in ("job_id", "status", "progress", "message", "output_url")}

# Japanese to Telugu local AI translation
import ctranslate2
import sentencepiece as spm

MODEL_DIR = Path(__file__).resolve().parent.parent / "models" / "nllb-ja-te"
translator = None
tokenizer = None

class TranslationRequest(BaseModel):
    text: str
    source_language: str = "jpn_Jpan"
    target_language: str = "tel_Telu"

@app.post("/translate/text")
def translate_text(body: TranslationRequest):
    global translator, tokenizer

    if not body.text.strip():
        raise HTTPException(400, "Text cannot be empty.")

    if len(body.text) > 1000:
        raise HTTPException(413, "Please send up to 1000 characters.")

    if body.source_language != "jpn_Jpan" or body.target_language != "tel_Telu":
        raise HTTPException(400, "Only Japanese to Telugu is currently supported.")

    if not MODEL_DIR.exists():
        raise HTTPException(500, "Translation model not found.")

    try:
        if translator is None:
            tokenizer = spm.SentencePieceProcessor()
            tokenizer.load(str(MODEL_DIR / "sentencepiece.bpe.model"))
            translator = ctranslate2.Translator(
                str(MODEL_DIR),
                device="cpu",
                compute_type="int8"
            )

        tokens = ["jpn_Jpan"] + tokenizer.encode(body.text, out_type=str) + ["</s>"]

        result = translator.translate_batch(
            [tokens],
            target_prefix=[["tel_Telu"]],
            beam_size=1,
            max_batch_size=1
        )

        output_tokens = result[0].hypotheses[0]
        if output_tokens and output_tokens[0] == "tel_Telu":
            output_tokens = output_tokens[1:]

        translated = tokenizer.decode(output_tokens)

        return {
            "source_text": body.text,
            "translated_text": translated,
            "source_language": "Japanese",
            "target_language": "Telugu",
            "status": "completed"
        }

    except Exception as e:
        raise HTTPException(500, f"Translation failed: {str(e)}")


# Japanese audio transcription using Faster-Whisper
from faster_whisper import WhisperModel

whisper_model = None

def transcribe_audio_path(audio_path: Path, diarization_audio_path: Path = None):
    """Transcribe an existing audio file without deleting it."""
    global whisper_model

    audio_path = Path(audio_path)
    if not audio_path.is_file():
        raise FileNotFoundError(f"Audio file not found: {audio_path}")

    if whisper_model is None:
        whisper_model = WhisperModel(
            "small",
            device="cpu",
            compute_type="int8"
        )

    speaker_segments = detect_speakers(diarization_audio_path or audio_path)
    speaker_voice_map = assign_speaker_voices(speaker_segments)

    segments, info = whisper_model.transcribe(
        str(audio_path),
        language="ja",
        beam_size=5,
        vad_filter=False,
        vad_parameters={
            "min_silence_duration_ms": 500,
            "speech_pad_ms": 200
        },
        condition_on_previous_text=False,
        temperature=0,
        word_timestamps=True
    )

    dialogue_segments = []
    segment_index = 0

    for segment in segments:
        original_text = segment.text.strip()
        if not original_text:
            continue

        words = segment.words or []

        if not words:
            best_speaker = match_speaker(
                segment.start, segment.end, speaker_segments
            )
            translated = translate_japanese_to_telugu(original_text)

            dialogue_segments.append({
                "segment_id": segment_index,
                "start": round(segment.start, 3),
                "end": round(segment.end, 3),
                "source_text": original_text,
                "translated_text": translated,
                "speaker_id": best_speaker,
                "voice": speaker_voice_map.get(best_speaker)
            })
            segment_index += 1
            continue

        word_groups = []
        current_group = None

        for word in words:
            best_speaker = match_speaker(
                word.start, word.end, speaker_segments
            )

            if current_group is None or current_group["speaker_id"] != best_speaker:
                if current_group is not None:
                    word_groups.append(current_group)

                current_group = {
                    "start": word.start,
                    "end": word.end,
                    "source_text": word.word,
                    "speaker_id": best_speaker
                }
            else:
                current_group["end"] = word.end
                current_group["source_text"] += word.word

        if current_group is not None:
            word_groups.append(current_group)

        for group in word_groups:
            group_text = group["source_text"].strip()
            if not group_text:
                continue

            translated = translate_japanese_to_telugu(group_text)

            dialogue_segments.append({
                "segment_id": segment_index,
                "start": round(group["start"], 3),
                "end": round(group["end"], 3),
                "source_text": group_text,
                "translated_text": translated,
                "speaker_id": group["speaker_id"],
                "voice": speaker_voice_map.get(group["speaker_id"])
            })
            segment_index += 1

    text_result = " ".join(
        item["source_text"] for item in dialogue_segments
    )
    translated_text = " ".join(
        item["translated_text"] for item in dialogue_segments
    )

    return {
        "translated_text": translated_text,
        "transcribed_text": text_result,
        "segments": dialogue_segments,
        "speaker_voice_map": speaker_voice_map,
        "detected_language": info.language,
        "status": "completed"
    }


@app.post("/transcribe/audio")
async def transcribe_audio(audio: UploadFile = File(...)):
    suffix = Path(audio.filename or "audio.wav").suffix or ".wav"
    audio_path = DATA / f"{uuid4()}{suffix}"

    try:
        with audio_path.open("wb") as out:
            shutil.copyfileobj(audio.file, out)

        return transcribe_audio_path(audio_path)

    except HTTPException:
        raise
    except Exception as e:
        raise HTTPException(500, f"Transcription failed: {str(e)}")
    finally:
        if audio_path.exists():
            audio_path.unlink()

# Automatic Japanese to Telugu translation
import ctranslate2
import sentencepiece as spm

translation_model = None
translation_tokenizer = None

def translate_japanese_to_telugu(text):
    global translation_model, translation_tokenizer

    if translation_model is None:
        model_dir = Path(__file__).resolve().parent.parent / "models" / "nllb-ja-te"

        translation_tokenizer = spm.SentencePieceProcessor()
        translation_tokenizer.load(str(model_dir / "sentencepiece.bpe.model"))

        translation_model = ctranslate2.Translator(
            str(model_dir),
            device="cpu",
            compute_type="int8"
        )

    tokens = ["jpn_Jpan"] + translation_tokenizer.encode(text, out_type=str) + ["</s>"]

    result = translation_model.translate_batch(
        [tokens],
        target_prefix=[["tel_Telu"]],
        beam_size=1,
        repetition_penalty=1.15,
        no_repeat_ngram_size=3,
        max_decoding_length=128
    )

    output = result[0].hypotheses[0]

    if output and output[0] == "tel_Telu":
        output = output[1:]

    return translation_tokenizer.decode(output)
0


from backend.tts_api import router as tts_router
app.include_router(tts_router)

from backend.tts_batch_api import (
    router as tts_batch_router,
    BatchRequest,
    BatchSegment,
    generate_batch,
)
app.include_router(tts_batch_router)
from backend.dub_segment_edit_api import router as dub_segment_edit_router
app.include_router(dub_segment_edit_router)




@app.post("/dub/auto")
async def automatic_dub(video: UploadFile = File(...)):
    """Create a complete Telugu-dubbed video from an uploaded episode."""
    import traceback
    from backend.audio_separation import separate_audio
    from backend.video_render import extract_video_audio, render_dubbed_video
    from backend.tts_batch_api import generate_audio_files

    job_id = str(uuid4())
    work_dir = DATA / "dub_work" / job_id
    output_dir = DATA / "dubbed"
    output_path = output_dir / f"{job_id}_telugu_dub.mp4"

    allowed_extensions = {
        ".mp4", ".mkv", ".mov", ".webm", ".avi", ".m4v"
    }
    extension = Path(video.filename or "").suffix.lower()

    if extension not in allowed_extensions:
        raise HTTPException(400, "Unsupported video format.")

    work_dir.mkdir(parents=True, exist_ok=True)
    output_dir.mkdir(parents=True, exist_ok=True)
    video_path = work_dir / f"source{extension}"

    try:
        with video_path.open("wb") as destination:
            shutil.copyfileobj(video.file, destination)

        if video_path.stat().st_size == 0:
            raise HTTPException(400, "Uploaded video is empty.")

        source_audio = work_dir / "source_audio.wav"
        extract_video_audio(video_path, source_audio)

        stems_dir = work_dir / "separated"
        stems = separate_audio(str(source_audio), str(stems_dir))

        result = transcribe_audio_path(Path(stems["vocals"]))
        segments = result.get("segments", [])

        if not segments:
            raise HTTPException(400, "No dialogue segments detected.")

        if len(segments) > 1000:
            raise HTTPException(400, "Episode has too many dialogue chunks (limit 1000).")

        tts_segments = []
        for item in segments:
            text = (item.get("translated_text") or "").strip()
            if not text:
                continue

            tts_segments.append({
                "speaker_id": str(item.get("speaker_id", "unknown")),
                "voice": item.get("voice") or "ahana",
                "text": text,
                "start": float(item["start"]),
                "end": float(item["end"]),
            })

        if not tts_segments:
            raise HTTPException(400, "No Telugu dialogue was generated.")

        audio_dir = work_dir / "tts_audio"
        manifest = generate_audio_files(tts_segments, audio_dir)

        render_dubbed_video(
            video_path=video_path,
            instrumental_path=Path(stems["instrumental"]),
            manifest=manifest,
            audio_dir=audio_dir,
            output_path=output_path,
        )

        return FileResponse(
            path=str(output_path),
            media_type="video/mp4",
            filename="telugu_dubbed_episode.mp4",
        )

    except HTTPException:
        raise
    except Exception as exc:
        traceback.print_exc()
        raise HTTPException(500, f"Automatic dubbing failed: {str(exc)}")
    finally:
        await video.close()
        shutil.rmtree(work_dir, ignore_errors=True)

# Two-step character voice selection workflow
import json
from uuid import UUID
from pydantic import BaseModel, Field


class DubGenerateRequest(BaseModel):
    session_id: str
    speaker_voices: dict[str, str] = Field(default_factory=dict)
    segment_emotions: dict[str, str] = Field(default_factory=dict)


class DubSegmentEditRequest(BaseModel):
    session_id: str
    segment_id: str
    text: str | None = Field(default=None, min_length=1, max_length=1000)
    voice: str | None = None
    emotion: str | None = Field(default=None, pattern="^(normal|powerful|angry|sad|calm|excited)$")



class DubSegmentSelectRequest(BaseModel):
    session_id: str
    segment_id: str
    version: int = Field(ge=1)

def process_dub_analysis(session_id: str, video_path: Path, session_dir: Path, reuse_audio: bool = False):
    """Run the existing analysis pipeline in the background."""
    import json
    import time
    import traceback
    from backend.audio_separation import separate_audio
    from backend.video_render import extract_video_audio

    started = time.time()

    def update(stage, progress, message):
        elapsed = int(time.time() - started)
        estimate = DUB_PROGRESS[session_id].get("estimated_total", 0)
        remaining = max(0, estimate - elapsed) if estimate else None
        DUB_PROGRESS[session_id].update({
            "stage": stage,
            "progress": progress,
            "message": message,
            "elapsed_seconds": elapsed,
            "eta_seconds": remaining,
        })

    try:
        update("audio_extraction", 5, "Extracting audio from episode...")
        source_audio = session_dir / "source_audio.wav"
        if reuse_audio:
            if not source_audio.is_file():
                raise FileNotFoundError(f"Existing audio not found: {source_audio}")
            update("audio_extraction", 5, "Using existing extracted episode audio...")
        else:
            extract_video_audio(video_path, source_audio)

        update("voice_separation", 15, "Separating dialogue and background music...")
        stems_dir = session_dir / "separated"

        def separation_progress(fraction):
            percent = 15 + int(fraction * 55)
            update(
                "voice_separation",
                percent,
                f"Separating dialogue and background music... {percent}%"
            )

        stems = separate_audio(
            str(source_audio),
            str(stems_dir),
            progress_callback=separation_progress
        )

        update("transcription", 75, "Recognizing Japanese dialogue and translating to Telugu...")
        result = transcribe_audio_path(Path(stems["vocals"]), source_audio)
        segments = result.get("segments", [])

        if not segments:
            raise RuntimeError("No dialogue segments detected.")
        if len(segments) > 1000:
            raise RuntimeError("Too many dialogue chunks (limit 1000).")

        update("character_detection", 92, "Detecting characters and preparing voice profiles...")
        normalized_segments = []
        for segment_index, item in enumerate(segments):
            speaker_id = str(item.get("speaker_id", "unknown"))
            normalized_segments.append({
                "segment_id": str(item.get("segment_id")) if item.get("segment_id") is not None else f"seg_{segment_index:04d}",
                "speaker_id": speaker_id,
                "source_text": item.get("source_text", ""),
                "translated_text": item.get("translated_text", ""),
                "start": float(item["start"]),
                "end": float(item["end"]),
            })

        speaker_ids = sorted({item["speaker_id"] for item in normalized_segments})
        original_map = {str(k): v for k, v in result.get("speaker_voice_map", {}).items()}
        default_voice_map = {
            str(speaker_id): (
                original_map.get(speaker_id)
                or original_map.get(str(speaker_id))
                or "ahana"
            )
            for speaker_id in speaker_ids
        }

        session_data = {
            "session_id": session_id,
            "video_path": str(video_path),
            "instrumental_path": str(Path(stems["instrumental"]).resolve()),
            "segments": normalized_segments,
            "speaker_ids": speaker_ids,
            "default_voice_map": default_voice_map,
        }

        (session_dir / "analysis.json").write_text(
            json.dumps(session_data, ensure_ascii=False, indent=2),
            encoding="utf-8",
        )

        response_data = {
            "session_id": session_id,
            "status": "analysis_completed",
            "speaker_ids": speaker_ids,
            "speaker_voice_map": default_voice_map,
            "segments": normalized_segments,
            "message": "Choose a voice for each character, then generate the Telugu dub.",
        }

        update("completed", 100, "Analysis complete. Choose a voice for each character.")
        DUB_PROGRESS[session_id]["result"] = response_data

    except Exception as exc:
        traceback.print_exc()
        DUB_PROGRESS[session_id].update({
            "stage": "failed",
            "progress": 0,
            "message": f"Analysis failed: {str(exc)}",
            "error": str(exc),
            "eta_seconds": None,
            "elapsed_seconds": int(time.time() - started),
        })


@app.post("/dub/analyze")
async def analyze_dub(background_tasks: BackgroundTasks, video: UploadFile = File(...)):
    """Save the uploaded episode and start background analysis."""
    import subprocess

    session_id = str(uuid4())
    session_dir = DATA / "dub_sessions" / session_id
    session_dir.mkdir(parents=True, exist_ok=True)

    extension = Path(video.filename or "").suffix.lower()
    allowed_extensions = {".mp4", ".mkv", ".mov", ".webm", ".avi", ".m4v"}

    if extension not in allowed_extensions:
        await video.close()
        shutil.rmtree(session_dir, ignore_errors=True)
        raise HTTPException(400, "Unsupported video format.")

    video_path = session_dir / f"source{extension}"

    try:
        with video_path.open("wb") as destination:
            shutil.copyfileobj(video.file, destination)

        if video_path.stat().st_size == 0:
            raise HTTPException(400, "Uploaded video is empty.")

        duration = 0.0
        try:
            probe = subprocess.run(
                [
                    "ffprobe", "-v", "error",
                    "-show_entries", "format=duration",
                    "-of", "default=noprint_wrappers=1:nokey=1",
                    str(video_path),
                ],
                capture_output=True, text=True, timeout=30,
            )
            duration = float(probe.stdout.strip())
        except Exception:
            pass

        # Approximate estimate based on the measured CPU separation speed.
        estimated_total = max(60, int(duration * 70)) if duration > 0 else 0

        DUB_PROGRESS[session_id] = {
            "session_id": session_id,
            "stage": "queued",
            "progress": 1,
            "message": "Upload complete. Preparing episode analysis...",
            "elapsed_seconds": 0,
            "eta_seconds": estimated_total or None,
            "estimated_total": estimated_total,
        }

        background_tasks.add_task(
            process_dub_analysis, session_id, video_path, session_dir
        )

        return {
            "session_id": session_id,
            "status": "processing",
            "message": "Upload complete. Episode analysis started.",
        }

    except HTTPException:
        shutil.rmtree(session_dir, ignore_errors=True)
        raise
    except Exception as exc:
        shutil.rmtree(session_dir, ignore_errors=True)
        raise HTTPException(500, f"Could not start analysis: {str(exc)}")
    finally:
        await video.close()



@app.post("/dub/analyze-existing/{session_id}")
async def analyze_existing_dub(session_id: str, background_tasks: BackgroundTasks):
    """Resume analysis using already extracted episode audio."""
    try:
        session_id = str(UUID(session_id))
    except ValueError:
        raise HTTPException(400, "Invalid session ID.")

    session_dir = DATA / "dub_sessions" / session_id
    video_path = session_dir / "source.mp4"
    source_audio = session_dir / "source_audio.wav"

    if not video_path.is_file():
        raise HTTPException(404, "Existing episode video not found.")
    if not source_audio.is_file():
        raise HTTPException(404, "Existing extracted audio not found.")
    if (session_dir / "analysis.json").exists():
        raise HTTPException(409, "Analysis already exists.")

    DUB_PROGRESS[session_id] = {
        "session_id": session_id,
        "stage": "queued",
        "progress": 1,
        "message": "Using existing extracted audio...",
        "elapsed_seconds": 0,
        "eta_seconds": None,
        "estimated_total": 0,
    }

    background_tasks.add_task(
        process_dub_analysis, session_id, video_path, session_dir, True
    )

    return {
        "session_id": session_id,
        "status": "processing",
        "message": "Analysis started using existing extracted audio.",
    }


@app.get("/dub/status/{session_id}")
async def get_dub_status(session_id: str):
    try:
        session_uuid = str(UUID(session_id))
    except ValueError:
        raise HTTPException(400, "Invalid session ID.")

    status = DUB_PROGRESS.get(session_uuid)
    if status is None:
        raise HTTPException(404, "Analysis session not found.")

    return dict(status)


@app.post("/dub/generate")
async def generate_selected_voice_dub(body: DubGenerateRequest):
    """Generate the final video using the user's voice choice for each speaker."""
    import traceback
    from backend.tts_batch_api import generate_audio_files, VALID_VOICES
    from backend.video_render import render_dubbed_video

    try:
        session_uuid = str(UUID(body.session_id))
    except ValueError:
        raise HTTPException(400, "Invalid session ID.")

    session_dir = DATA / "dub_sessions" / session_uuid
    analysis_file = session_dir / "analysis.json"

    if not analysis_file.is_file():
        raise HTTPException(404, "Analysis session not found. Analyze the video again.")

    try:
        session_data = json.loads(analysis_file.read_text(encoding="utf-8"))
        segments = session_data["segments"]
        speaker_ids = set(session_data["speaker_ids"])
        default_voice_map = session_data["default_voice_map"]

        unknown_speakers = set(body.speaker_voices) - speaker_ids
        if unknown_speakers:
            raise HTTPException(400, f"Unknown speaker IDs: {sorted(unknown_speakers)}")

        voice_map = dict(default_voice_map)
        voice_map.update(body.speaker_voices)

        for speaker_id, voice in voice_map.items():
            if voice not in VALID_VOICES:
                raise HTTPException(400, f"Invalid Mithi voice for {speaker_id}: {voice}")

        tts_segments = []
        for index, item in enumerate(segments):
            text = (item.get("translated_text") or "").strip()
            if not text:
                continue

            speaker_id = str(item["speaker_id"])
            segment_id = str(item.get("segment_id")) if item.get("segment_id") is not None else f"seg_{index:04d}"
            emotion = body.segment_emotions.get(segment_id, "normal")
            if emotion not in {"normal", "powerful", "angry", "sad", "calm", "excited"}:
                raise HTTPException(400, f"Invalid emotion for {segment_id}: {emotion}")

            tts_segments.append({
                "segment_id": segment_id,
                "speaker_id": speaker_id,
                "voice": voice_map.get(speaker_id, "ahana"),
                "emotion": emotion,
                "text": text,
                "start": float(item["start"]),
                "end": float(item["end"]),
            })

        if not tts_segments:
            raise HTTPException(400, "No Telugu dialogue available.")

        audio_dir = session_dir / "tts_audio"
        manifest = generate_audio_files(tts_segments, audio_dir)
        (session_dir / "tts_manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")

        output_dir = DATA / "dubbed"
        output_dir.mkdir(parents=True, exist_ok=True)
        output_path = output_dir / f"{session_uuid}_character_voices.mp4"

        render_dubbed_video(
            video_path=Path(session_data["video_path"]),
            instrumental_path=Path(session_data["instrumental_path"]),
            manifest=manifest,
            audio_dir=audio_dir,
            output_path=output_path,
        )

        return FileResponse(
            path=str(output_path),
            media_type="video/mp4",
            filename="telugu_character_voice_dub.mp4",
        )

    except HTTPException:
        raise
    except Exception as exc:
        traceback.print_exc()
        raise HTTPException(500, f"Dubbing generation failed: {str(exc)}")
