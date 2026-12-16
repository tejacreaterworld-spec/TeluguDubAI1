from pathlib import Path
import os
import subprocess
import tempfile
import time

ROOT = Path(__file__).resolve().parent.parent

MODEL_PATH = (
    ROOT / "models/bs-roformer/"
    "roformer-model-bs-roformer-vocals-ft1-by-anvuew/"
    "bs_roformer_ft1_anvuew_sdr_12.55.ckpt"
)

CONFIG_PATH = (
    ROOT / "models/bs-roformer/"
    "roformer-model-bs-roformer-vocals-ft1-by-anvuew/"
    "anvuew_bs_roformer_config.yaml"
)

INFER = ROOT / ".venv/bin/bs-roformer-infer"


def separate_audio(audio_path: str, output_dir: str, progress_callback=None) -> dict:
    audio_path = Path(audio_path).resolve()
    output_dir = Path(output_dir).resolve()
    output_dir.mkdir(parents=True, exist_ok=True)

    if not audio_path.is_file():
        raise FileNotFoundError(f"Audio not found: {audio_path}")

    for path in (MODEL_PATH, CONFIG_PATH, INFER):
        if not path.exists():
            raise FileNotFoundError(f"Required BS-Roformer file missing: {path}")

    with tempfile.TemporaryDirectory(
        prefix="roformer_", dir=str(output_dir)
    ) as temp:
        temp = Path(temp)
        input_dir = temp / "input"
        input_dir.mkdir()

        prepared_audio = input_dir / "source.wav"

        convert = [
            "ffmpeg", "-y", "-i", str(audio_path),
            "-vn", "-ac", "2", "-ar", "44100",
            "-c:a", "pcm_s16le", str(prepared_audio)
        ]
        result = subprocess.run(
            convert, capture_output=True, text=True
        )
        if result.returncode != 0:
            raise RuntimeError(
                f"Audio conversion failed: {result.stderr[-3000:]}"
            )

        command = [
            str(INFER),
            "--model_type", "bs_roformer",
            "--config_path", str(CONFIG_PATH),
            "--model_path", str(MODEL_PATH),
            "--input_folder", str(input_dir),
            "--store_dir", str(output_dir),
            "--device", "cpu",
            "--output_format", "wav_s16",
        ]

        progress_file = temp / "progress.txt"
        log_file = temp / "roformer.log"
        env = os.environ.copy()
        env["TELUGUDUBAI_PROGRESS_FILE"] = str(progress_file)

        with log_file.open("w") as log:
            process = subprocess.Popen(
                command, stdout=log, stderr=subprocess.STDOUT,
                text=True, env=env
            )
            started = time.time()
            last_progress = -1

            while process.poll() is None:
                if time.time() - started > 7200:
                    process.kill()
                    process.wait()
                    raise TimeoutError("BS-Roformer separation timed out.")

                if progress_file.exists():
                    try:
                        done, total = map(int, progress_file.read_text().split())
                        if total > 0:
                            fraction = min(1.0, done / total)
                            percent = int(fraction * 100)
                            if percent != last_progress and progress_callback:
                                progress_callback(fraction)
                            last_progress = percent
                    except (ValueError, OSError):
                        pass

                time.sleep(1)

        if process.returncode != 0:
            log_text = log_file.read_text(errors="replace")
            raise RuntimeError(f"BS-Roformer failed: {log_text[-4000:]}")

        if progress_callback:
            progress_callback(1.0)

    vocals = output_dir / "source_vocals.wav"
    instrumental = output_dir / "source_instrumental.wav"

    if not vocals.is_file() or not instrumental.is_file():
        raise RuntimeError("BS-Roformer did not create both audio stems.")

    return {
        "vocals": str(vocals),
        "instrumental": str(instrumental),
    }
