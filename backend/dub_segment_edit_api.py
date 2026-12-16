import json
import re
import shutil
from pathlib import Path
from uuid import UUID

from fastapi import APIRouter, HTTPException
from fastapi.responses import FileResponse
from pydantic import BaseModel, Field

from backend.tts_batch_api import generate_audio_files, VALID_VOICES
from backend.video_render import render_dubbed_video

router = APIRouter()
SESSION_ROOT = Path("uploads") / "dub_sessions"


class ExportRequest(BaseModel):
    session_id: str


class SegmentEditRequest(BaseModel):
    session_id: str
    segment_id: str
    text: str | None = Field(default=None, min_length=1, max_length=1000)
    voice: str | None = None
    emotion: str | None = Field(default=None, pattern="^(normal|powerful|angry|sad|calm|excited)$")


class SegmentSelectRequest(BaseModel):
    session_id: str
    segment_id: str
    version: int = Field(ge=1)


def _session(session_id: str) -> tuple[Path, dict]:
    try:
        sid = str(UUID(session_id))
    except ValueError:
        raise HTTPException(status_code=400, detail="Invalid session_id")
    folder = SESSION_ROOT / sid
    analysis_file = folder / "analysis.json"
    if not analysis_file.is_file():
        raise HTTPException(status_code=404, detail="Dub session not found")
    data = json.loads(analysis_file.read_text(encoding="utf-8"))
    return folder, data


def _load_edits(folder: Path) -> dict:
    path = folder / "segment_edits.json"
    if not path.exists():
        return {}
    return json.loads(path.read_text(encoding="utf-8"))


def _save_edits(folder: Path, edits: dict) -> None:
    path = folder / "segment_edits.json"
    temp = folder / "segment_edits.json.tmp"
    temp.write_text(json.dumps(edits, ensure_ascii=False, indent=2), encoding="utf-8")
    temp.replace(path)


def _segment(folder: Path, data: dict, segment_id: str) -> tuple[dict, int]:
    for index, item in enumerate(data.get("segments", [])):
        raw_id = item.get("segment_id")
        current_id = str(raw_id) if raw_id is not None else f"seg_{index:04d}"
        if current_id == segment_id:
            return item, index
    raise HTTPException(status_code=404, detail="Dialogue segment not found")


def _initial_manifest(folder: Path) -> list[dict]:
    path = folder / "tts_manifest.json"
    if not path.is_file():
        raise HTTPException(status_code=409, detail="Generate the initial dub first")
    return json.loads(path.read_text(encoding="utf-8"))


def _selected_version(edits, segment_id):
    entry = edits.get(segment_id, {})
    selected = entry.get("selected_version")
    return next((v for v in entry.get("versions", []) if v.get("version") == selected), None)


@router.get("/dub/session/{session_id}")
def get_dub_session(session_id: str):
    folder, data = _session(session_id)
    manifest = _initial_manifest(folder)
    edits = _load_edits(folder)

    manifest_by_id = {
        str(item.get("segment_id")): item
        for item in manifest
        if item.get("segment_id") is not None
    }

    segments = []
    for index, item in enumerate(data.get("segments", [])):
        segment_id = str(item.get("segment_id") or f"seg_{index:04d}")
        original = manifest_by_id.get(segment_id, {})
        selected = _selected_version(edits, segment_id)

        segments.append({
            "segment_id": segment_id,
            "speaker_id": str(item.get("speaker_id", original.get("speaker_id", "unknown"))),
            "source_text": item.get("source_text", ""),
            "translated_text": (
                selected.get("text") if selected
                else original.get("text", item.get("translated_text", ""))
            ),
            "start": float(item.get("start", original.get("start", 0))),
            "end": float(item.get("end", original.get("end", 0))),
            "voice": selected.get("voice") if selected else original.get("voice"),
            "emotion": selected.get("emotion", "normal") if selected else original.get("emotion", "normal"),
        })

    return {
        "session_id": session_id,
        "segments": segments,
        "speaker_ids": data.get("speaker_ids", []),
    }


@router.post("/dub/segment/edit")
def edit_segment(body: SegmentEditRequest):
    if body.text is None and body.voice is None and body.emotion is None:
        raise HTTPException(400, "Provide text, voice, or emotion to change")
    folder, data = _session(body.session_id)
    edits = _load_edits(folder)
    segment, index = _segment(folder, data, body.segment_id)
    manifest = _initial_manifest(folder)
    original = next((item for item in manifest if item.get("segment_id") == body.segment_id), None)
    if original is None:
        raise HTTPException(409, "Initial audio manifest is missing this dialogue segment")
    selected = _selected_version(edits, body.segment_id)
    new_text = body.text if body.text is not None else (selected["text"] if selected else original["text"])
    new_voice = body.voice if body.voice is not None else (selected["voice"] if selected else original["voice"])
    new_emotion = body.emotion if body.emotion is not None else (selected.get("emotion", "normal") if selected else original.get("emotion", "normal"))
    if new_voice not in VALID_VOICES:
        raise HTTPException(400, "Invalid voice")
    version = max([v["version"] for v in edits.get(body.segment_id, {}).get("versions", [])], default=0) + 1
    version_dir = folder / "segment_versions" / body.segment_id / f"v{version:03d}"
    version_dir.mkdir(parents=True, exist_ok=True)
    payload = [{"speaker_id": str(original["speaker_id"]), "voice": new_voice, "emotion": new_emotion, "text": new_text, "start": float(original["start"]), "end": float(original["end"])}]
    try:
        generated = generate_audio_files(payload, version_dir)
    except Exception as exc:
        raise HTTPException(500, f"Segment audio generation failed: {exc}")
    versions = edits.get(body.segment_id, {}).get("versions", [])
    versions.append({"version": version, "text": new_text, "voice": new_voice, "emotion": new_emotion, "filename": str((version_dir / generated[0]["filename"]).relative_to(folder))})
    entry = edits.get(body.segment_id, {})
    entry["versions"] = versions
    edits[body.segment_id] = entry
    _save_edits(folder, edits)
    return {"segment_id": body.segment_id, "version": version, "versions": versions}


@router.get("/dub/segment/preview")
def preview_segment(session_id: str, segment_id: str, version: int):
    folder, data = _session(session_id)
    _segment(folder, data, segment_id)
    edits = _load_edits(folder)
    entry = edits.get(segment_id, {})
    selected = next(
        (v for v in entry.get("versions", []) if v.get("version") == version),
        None
    )
    if selected is None:
        raise HTTPException(404, "Segment preview version not found")

    audio_path = (folder / selected["filename"]).resolve()
    if not audio_path.is_relative_to(folder.resolve()):
        raise HTTPException(400, "Invalid preview audio path")
    if not audio_path.is_file():
        raise HTTPException(404, "Preview audio file not found")

    return FileResponse(audio_path, media_type="audio/wav", filename=audio_path.name)


@router.get("/dub/segment/history")
def segment_history(session_id: str, segment_id: str):
    folder, data = _session(session_id)
    _segment(folder, data, segment_id)
    edits = _load_edits(folder)
    entry = edits.get(segment_id, {})
    return {"segment_id": segment_id, "selected_version": entry.get("selected_version", 0), "versions": entry.get("versions", [])}


@router.post("/dub/segment/select")
def select_segment_version(body: SegmentSelectRequest):
    folder, data = _session(body.session_id)
    _segment(folder, data, body.segment_id)
    edits = _load_edits(folder)
    entry = edits.get(body.segment_id, {})
    versions = entry.get("versions", [])
    if not any(v.get("version") == body.version for v in versions):
        raise HTTPException(404, "Segment version not found")
    entry["selected_version"] = body.version
    edits[body.segment_id] = entry
    _save_edits(folder, edits)
    return {"segment_id": body.segment_id, "selected_version": body.version}


@router.post("/dub/export")
def export_selective_dub(body: ExportRequest):
    folder, data = _session(body.session_id)
    manifest = _initial_manifest(folder)
    edits = _load_edits(folder)
    export_audio = folder / "export_audio"
    export_audio.mkdir(parents=True, exist_ok=True)
    export_manifest = []
    for index, item in enumerate(manifest):
        segment_id = item.get("segment_id")
        selected = _selected_version(edits, segment_id) if segment_id else None
        if selected:
            source = folder / selected["filename"]
        else:
            source = folder / "tts_audio" / item["filename"]
        if not source.is_file():
            raise HTTPException(404, f"Audio file missing: {source.name}")
        filename = f"segment_{index:04d}.wav"
        shutil.copy2(source, export_audio / filename)
        export_item = dict(item)
        export_item["filename"] = filename
        export_manifest.append(export_item)
    output_dir = Path("uploads") / "dubbed"
    output_dir.mkdir(parents=True, exist_ok=True)
    output_path = output_dir / f"{body.session_id}_selective_edit.mp4"
    try:
        render_dubbed_video(
            video_path=Path(data["video_path"]),
            instrumental_path=Path(data["instrumental_path"]),
            manifest=export_manifest,
            audio_dir=export_audio,
            output_path=output_path,
        )
    except Exception as exc:
        raise HTTPException(500, f"Video export failed: {exc}")
    return FileResponse(
        output_path,
        media_type="video/mp4",
        filename=output_path.name,
    )
