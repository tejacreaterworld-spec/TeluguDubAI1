# Minimal API contract scaffold
from fastapi import FastAPI, UploadFile, File, Form, HTTPException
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
                threshold=0.7
            ),
            min_duration_on=0.3,
            min_duration_off=0.5
        )

        if not config.validate():
            raise RuntimeError("Speaker diarization configuration is invalid")

        diarizer = sherpa_onnx.OfflineSpeakerDiarization(config)

    return diarizer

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

@app.post("/transcribe/audio")
async def transcribe_audio(audio: UploadFile = File(...)):
    global whisper_model

    suffix = Path(audio.filename or "audio.wav").suffix or ".wav"
    audio_path = DATA / f"{uuid4()}{suffix}"

    try:
        with audio_path.open("wb") as out:
            shutil.copyfileobj(audio.file, out)

        if whisper_model is None:
            whisper_model = WhisperModel(
                "small",
                device="cpu",
                compute_type="int8"
            )

        speaker_segments = detect_speakers(audio_path)

        segments, info = whisper_model.transcribe(
            str(audio_path),
            language="ja",
            beam_size=5,
            vad_filter=True,
            vad_parameters={
                "min_silence_duration_ms": 500,
                "speech_pad_ms": 200
            },
            condition_on_previous_text=False,
            temperature=0
        )

        dialogue_segments = []
        for index, segment in enumerate(segments):
            original_text = segment.text.strip()
            if not original_text:
                continue

            translated = translate_japanese_to_telugu(original_text)

            best_speaker = None
            best_overlap = 0.0

            for speaker_segment in speaker_segments:
                overlap = max(
                    0.0,
                    min(segment.end, speaker_segment.end)
                    - max(segment.start, speaker_segment.start)
                )

                if overlap > best_overlap:
                    best_overlap = overlap
                    best_speaker = speaker_segment.speaker

            dialogue_segments.append({
                "segment_id": index,
                "start": round(segment.start, 3),
                "end": round(segment.end, 3),
                "source_text": original_text,
                "translated_text": translated,
                "speaker_id": best_speaker
            })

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
            "detected_language": info.language,
            "status": "completed"
        }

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
