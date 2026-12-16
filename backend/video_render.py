from pathlib import Path
import subprocess
import json


def run_ffmpeg(command):
    result = subprocess.run(command, capture_output=True, text=True)
    if result.returncode != 0:
        raise RuntimeError((result.stderr or "FFmpeg failed")[-4000:])


def extract_video_audio(video_path, audio_path):
    run_ffmpeg([
        "ffmpeg", "-y", "-i", str(video_path),
        "-map", "0:a:0", "-vn", "-ac", "2", "-ar", "44100",
        "-c:a", "pcm_s16le", str(audio_path)
    ])


def render_dubbed_video(video_path, instrumental_path,
                        manifest, audio_dir, output_path):
    video_path = Path(video_path)
    instrumental_path = Path(instrumental_path)
    audio_dir = Path(audio_dir)
    output_path = Path(output_path)

    probe = subprocess.run(
        ["ffprobe", "-v", "error", "-show_entries",
         "format=duration", "-of", "json", str(video_path)],
        capture_output=True, text=True, check=True
    )
    duration = float(json.loads(probe.stdout)["format"]["duration"])

    output_path.parent.mkdir(parents=True, exist_ok=True)
    command = ["ffmpeg", "-y", "-i", str(video_path), "-i", str(instrumental_path)]
    for item in manifest:
        command += ["-i", str(audio_dir / item["filename"])]

    filters = [
        f"[1:a]atrim=duration={duration},asetpts=PTS-STARTPTS[bg]"
    ]
    labels = ["[bg]"]

    for index, item in enumerate(manifest, start=2):
        start = max(0.0, float(item["start"]))
        end = min(duration, float(item["end"]))
        target = end - start

        if target <= 0:
            continue

        speed = 1.0
        audio_file = audio_dir / item["filename"]

        probe_audio = subprocess.run(
            ["ffprobe", "-v", "error", "-show_entries",
             "format=duration", "-of", "json", str(audio_file)],
            capture_output=True, text=True, check=True
        )
        source_duration = float(json.loads(probe_audio.stdout)["format"]["duration"])

        if source_duration > 0:
            speed = max(0.75, min(1.5, source_duration / target))

        label = f"voice{index}"
        delay_ms = round(start * 1000)

        filters.append(
            f"[{index}:a]asetpts=PTS-STARTPTS,"
            f"atempo={speed:.5f},"
            f"apad,atrim=duration={target:.3f},"
            f"adelay={delay_ms}|{delay_ms}[{label}]"
        )
        labels.append(f"[{label}]")

    filters.append(
        "".join(labels) +
        f"amix=inputs={len(labels)}:duration=first:"
        "dropout_transition=0:normalize=0,"
        f"atrim=duration={duration},"
        "alimiter=limit=0.95[mix]"
    )

    command += [
        "-filter_complex", ";".join(filters),
        "-map", "0:v:0", "-map", "[mix]",
        "-c:v", "copy", "-c:a", "aac",
        "-b:a", "192k", "-t", str(duration),
        "-movflags", "+faststart", str(output_path)
    ]

    run_ffmpeg(command)

    if not output_path.is_file():
        raise RuntimeError("Final dubbed video was not created.")

    return str(output_path)
