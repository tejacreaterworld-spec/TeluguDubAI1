import json
import shutil
import subprocess
import zipfile
from pathlib import Path
from uuid import uuid4
from fastapi import APIRouter, HTTPException
from fastapi.responses import FileResponse
from pydantic import BaseModel, Field

ROOT = Path(__file__).resolve().parent.parent
OUTPUT_DIR = ROOT / "uploads" / "tts"
OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
WORKER = ROOT / "backend" / "mithi_batch_worker.py"
PYTHON = ROOT / ".venv-mithi" / "bin" / "python"

VALID_VOICES = {
    "satvik", "charvi", "ahana", "vaidehi", "malini",
    "jahnavi", "anirban", "nakul", "vasant", "siddhant"
}

router = APIRouter()

class BatchSegment(BaseModel):
    speaker_id: str = Field(min_length=1, max_length=100)
    voice: str
    emotion: str = Field(default="normal", pattern="^(normal|powerful|angry|sad|calm|excited)$")
    text: str = Field(min_length=1, max_length=1000)
    start: float = Field(default=0, ge=0)
    end: float = Field(default=0, ge=0)

class BatchRequest(BaseModel):
    segments: list[BatchSegment] = Field(min_length=1, max_length=100)

def generate_audio_files(segments: list[dict], audio_dir: Path) -> list[dict]:
    """Generate TTS WAV files and return their timing/voice manifest."""
    if not WORKER.is_file() or not PYTHON.is_file():
        raise RuntimeError("Mithi batch worker or Python environment missing.")

    for segment in segments:
        if segment["voice"] not in VALID_VOICES:
            raise ValueError(f"Invalid Mithi voice: {segment['voice']}")
        if not segment["text"].strip():
            raise ValueError("Segment text cannot be empty.")
        if segment["end"] < segment["start"]:
            raise ValueError("Segment end cannot be before start.")

    audio_dir = Path(audio_dir).resolve()
    audio_dir.mkdir(parents=True, exist_ok=True)
    request_file = audio_dir.parent / f"request_{uuid4().hex}.json"

    request_file.write_text(
        json.dumps({"segments": segments}, ensure_ascii=False),
        encoding="utf-8"
    )

    try:
        result = subprocess.run(
            [str(PYTHON), str(WORKER), str(request_file), str(audio_dir)],
            cwd=str(ROOT),
            capture_output=True,
            text=True,
            timeout=1800,
        )

        if result.returncode != 0:
            raise RuntimeError(
                (result.stderr or result.stdout or "Batch generation failed")[-3000:]
            )

        manifest = []
        for index, segment in enumerate(segments):
            filename = f"segment_{index:04d}.wav"
            if not (audio_dir / filename).is_file():
                raise RuntimeError(f"Missing generated audio: {filename}")
            manifest.append({**segment, "filename": filename})

        return manifest
    finally:
        request_file.unlink(missing_ok=True)


@router.post("/tts/batch")
def generate_batch(body: BatchRequest):
    segments = [item.model_dump() for item in body.segments]
    batch_id = str(uuid4())
    work_dir = OUTPUT_DIR / f"batch_{batch_id}"
    audio_dir = work_dir / "audio"
    zip_file = OUTPUT_DIR / f"batch_{batch_id}.zip"
    work_dir.mkdir(parents=True)

    try:
        manifest = generate_audio_files(segments, audio_dir)
        manifest_file = work_dir / "manifest.json"
        manifest_file.write_text(
            json.dumps(manifest, ensure_ascii=False, indent=2),
            encoding="utf-8"
        )

        with zipfile.ZipFile(zip_file, "w", zipfile.ZIP_DEFLATED) as archive:
            for item in manifest:
                archive.write(audio_dir / item["filename"], item["filename"])
            archive.write(manifest_file, "manifest.json")

        return FileResponse(
            zip_file,
            media_type="application/zip",
            filename="telugu_dub_batch.zip"
        )
    except Exception as error:
        if zip_file.exists():
            zip_file.unlink()
        raise HTTPException(500, f"Batch TTS failed: {str(error)}")
    finally:
        shutil.rmtree(work_dir, ignore_errors=True)
