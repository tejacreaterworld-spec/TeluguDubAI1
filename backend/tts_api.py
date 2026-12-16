import sys
import subprocess
from pathlib import Path
from uuid import uuid4

from fastapi import APIRouter, HTTPException
from fastapi.responses import FileResponse
from pydantic import BaseModel
from scipy.io import wavfile

ROOT = Path(__file__).resolve().parent.parent
MODEL_DIR = ROOT / "models" / "lyric-lite-tts-te"
VOICE_DIR = MODEL_DIR / "voices"
OUTPUT_DIR = ROOT / "uploads" / "tts"
OUTPUT_DIR.mkdir(parents=True, exist_ok=True)

sys.path.insert(0, str(MODEL_DIR))
from inference import load_model, prepare_text, speak

router = APIRouter()
tts_model = None
voice_states = {}

class TTSRequest(BaseModel):
    text: str
    voice: str = "ahana"

@router.post("/tts/generate")
def generate_tts(body: TTSRequest):
    global tts_model

    if not body.text.strip():
        raise HTTPException(400, "Text cannot be empty.")

    if len(body.text) > 1000:
        raise HTTPException(413, "Maximum 1000 characters allowed.")

    voice_files = {
        "ahana": VOICE_DIR / "ahana.wav",
        "satvik": None,
        "anirban": None,
        "nakul": None,
        "vasant": None,
        "siddhant": None,
        "charvi": None,
        "vaidehi": None,
        "malini": None,
        "jahnavi": None,
        "hero": VOICE_DIR / "custom" / "hero.wav",
        "hero_new": VOICE_DIR / "custom" / "hero_new.wav",
        "villain": VOICE_DIR / "custom" / "villain.wav",
        "energetic": VOICE_DIR / "custom" / "energetic.wav",
    }
    if body.voice not in voice_files:
        raise HTTPException(400, "Invalid voice selected.")

    try:
        if body.voice in ("satvik", "anirban", "nakul", "vasant", "siddhant", "ahana", "charvi", "vaidehi", "malini", "jahnavi"):
            mithi_python = ROOT / ".venv-mithi" / "bin" / "python"
            mithi_script = ROOT / "models" / "mithi-v1-edge" / "run.py"
            output_file = OUTPUT_DIR / f"{uuid4()}.wav"

            result = subprocess.run(
                [
                    str(mithi_python),
                    str(mithi_script),
                    "--device", "cpu",
                    "--threads", "4",
                    "--lang", "te",
                    "--voice", body.voice,
                    "--text", body.text,
                    "--out", str(output_file),
                ],
                cwd=str(ROOT),
                capture_output=True,
                text=True,
                timeout=300,
            )

            if result.returncode != 0 or not output_file.is_file():
                raise RuntimeError(
                    (result.stderr or result.stdout or "Mithi generation failed")[-1500:]
                )

            return FileResponse(
                output_file,
                media_type="audio/wav",
                filename=f"{body.voice}.wav"
            )

        if tts_model is None:
            tts_model = load_model()

        if body.voice not in voice_states:
            voice_path = voice_files[body.voice]
            voice_states[body.voice] = tts_model.get_state_for_audio_prompt(voice_path)

        text = prepare_text(body.text)
        audio = speak(tts_model, voice_states[body.voice], text)

        output_file = OUTPUT_DIR / f"{uuid4()}.wav"
        wavfile.write(
            str(output_file),
            tts_model.sample_rate,
            audio.detach().cpu().numpy()
        )

        return FileResponse(
            output_file,
            media_type="audio/wav",
            filename="telugu_dub.wav"
        )

    except Exception as e:
        raise HTTPException(500, f"TTS generation failed: {str(e)}")
