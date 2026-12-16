import importlib.util
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MITHI_DIR = ROOT / "models" / "mithi-v1-edge"

def main():
    request_file = Path(sys.argv[1])
    output_dir = Path(sys.argv[2])
    output_dir.mkdir(parents=True, exist_ok=True)

    with request_file.open(encoding="utf-8") as f:
        request = json.load(f)

    spec = importlib.util.spec_from_file_location(
        "mithi_run", MITHI_DIR / "run.py"
    )
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)

    tts = module.Mithi(device="cpu")

    for index, segment in enumerate(request["segments"]):
        audio = tts.synthesize(
            segment["text"],
            lang="te",
            voice=segment["voice"],
            emotion=segment.get("emotion", "normal")
        )
        output_file = output_dir / f"segment_{index:04d}.wav"
        tts.save(audio, str(output_file))
        print(f"Generated {output_file.name}", file=sys.stderr)

    print("BATCH_SUCCESS")

if __name__ == "__main__":
    main()
