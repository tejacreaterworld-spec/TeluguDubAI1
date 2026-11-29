# Minimal API contract scaffold
from fastapi import FastAPI, UploadFile, File, Form, HTTPException
from pydantic import BaseModel, HttpUrl
from uuid import uuid4
from pathlib import Path
import shutil

app = FastAPI(title="TeluguDub AI API")
DATA = Path("uploads")
DATA.mkdir(exist_ok=True)
JOBS = {}

class UrlJob(BaseModel):
    url: HttpUrl
    target_language: str = "te"
    voice_style: str = "anime_cinematic"

@app.post("/jobs/upload")
async def upload_job(
    video: UploadFile = File(...),
    target_language: str = Form("te"),
    voice_style: str = Form("anime_cinematic")
):
    if not video.content_type or not video.content_type.startswith("video/"):
        raise HTTPException(415, "Please upload a video file.")
    job_id = str(uuid4())
    suffix = Path(video.filename or "episode.mp4").suffix[:12]
    destination = DATA / f"{job_id}{suffix}"
    with destination.open("wb") as out:
        shutil.copyfileobj(video.file, out)
    JOBS[job_id] = {
        "job_id": job_id, "status": "needs_pipeline", "progress": 0,
        "message": "Upload received. Configure the AI dubbing worker to process this job.",
        "source_file": str(destination), "target_language": target_language,
        "voice_style": voice_style, "output_url": None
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
        "voice_style": body.voice_style, "output_url": None
    }
    return {"job_id": job_id, "status": "needs_pipeline", "message": JOBS[job_id]["message"]}

@app.get("/jobs/{job_id}")
async def get_job(job_id: str):
    if job_id not in JOBS:
        raise HTTPException(404, "Job not found")
    job = JOBS[job_id]
    return {k: job.get(k) for k in ("job_id", "status", "progress", "message", "output_url")}
