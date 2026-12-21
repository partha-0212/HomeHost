#!/usr/bin/env python3
"""Generate the fixed Mochi Kiki voice bank locally; no hosted TTS or LLM calls."""
from __future__ import annotations

import argparse
import hashlib
import json
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
CATALOG = ROOT / "android/app/build/generated/mochi-voice/voice-lines.json"
OUTPUT = ROOT / "android/app/src/mochiLab/assets/mochi_voice/kiki"
MANIFEST = OUTPUT / "manifest.json"
MODEL = "KittenML/kitten-tts-mini-0.8"
VOICE = "Kiki"


def sha256_text(value: str) -> str:
    return hashlib.sha256(value.encode("utf-8")).hexdigest()


def output_name(line_id: str) -> str:
    return line_id.replace(".", "_") + ".ogg"


def run_export() -> None:
    gradle = shutil.which("gradle")
    if not gradle:
        raise RuntimeError("Gradle 8.11.1 must be installed and available on PATH.")
    subprocess.run(
        [gradle, "-p", str(ROOT / "android"), "--no-daemon",
         ":app:testMochiLabDebugUnitTest", "--tests",
         "com.homehost.redmipad.MochiVoiceCatalogTest"],
        check=True,
    )
    if not CATALOG.is_file():
        raise RuntimeError(f"Catalog export did not create {CATALOG}")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--speed", type=float, default=1.0,
                        help="Kiki speed multiplier; audition 0.95–1.05 before changing it.")
    parser.add_argument("--limit", type=int, default=0,
                        help="Generate only the first N lines (useful for a small audition pack).")
    parser.add_argument("--force", action="store_true",
                        help="Regenerate clips even when the source text hash matches.")
    parser.add_argument("--skip-export", action="store_true",
                        help="Use an existing Gradle-exported voice-lines.json.")
    args = parser.parse_args()

    if not 0.7 <= args.speed <= 1.5:
        parser.error("--speed must be between 0.7 and 1.5")
    if shutil.which("ffmpeg") is None:
        raise RuntimeError("ffmpeg is required to encode compact OGG clips. Install it and retry.")

    if not args.skip_export:
        run_export()
    if not CATALOG.is_file():
        raise RuntimeError(f"Missing catalog: {CATALOG}. Run the catalog export first.")

    try:
        from kittentts import KittenTTS
        import soundfile as sf
    except ImportError as exc:
        raise RuntimeError(
            "Install the pinned Kitten TTS 0.8.1 wheel and soundfile first; see "
            "docs/MOCHI-VOICE-AUDITION.md."
        ) from exc

    data = json.loads(CATALOG.read_text(encoding="utf-8"))
    lines = data.get("lines", [])
    if args.limit:
        lines = lines[:args.limit]
    OUTPUT.mkdir(parents=True, exist_ok=True)
    previous = {}
    if MANIFEST.is_file():
        try:
            previous = {x["id"]: x for x in json.loads(MANIFEST.read_text(encoding="utf-8")).get("clips", [])}
        except (ValueError, KeyError, TypeError):
            previous = {}

    print(f"Loading {MODEL}; voice={VOICE}; speed={args.speed:.2f}")
    tts = KittenTTS(MODEL)
    clips = dict(previous)
    generated = 0
    skipped = 0

    with tempfile.TemporaryDirectory(prefix="mochi-kiki-") as temp_dir:
        temp = Path(temp_dir)
        for index, line in enumerate(lines, start=1):
            line_id = line["id"]
            text = line["text"].strip()
            digest = sha256_text(text)
            name = output_name(line_id)
            destination = OUTPUT / name
            old = previous.get(line_id, {})
            if (not args.force and destination.is_file()
                    and old.get("text_sha256") == digest):
                skipped += 1
                continue

            wav = temp / f"line-{index:04d}.wav"
            tts.generate_to_file(text, str(wav), voice=VOICE, speed=args.speed,
                                 sample_rate=24_000)
            subprocess.run(
                ["ffmpeg", "-hide_banner", "-loglevel", "error", "-y",
                 "-i", str(wav), "-ac", "1", "-ar", "24000",
                 "-c:a", "libvorbis", "-q:a", "3", str(destination)],
                check=True,
            )
            clips[line_id] = {
                "id": line_id,
                "file": name,
                "text_sha256": digest,
                "model": MODEL,
                "voice": VOICE,
                "speed": args.speed,
            }
            generated += 1
            print(f"[{index}/{len(lines)}] {line_id}")

    ordered = [clips[line["id"]] for line in lines if line["id"] in clips]
    manifest = {
        "model": MODEL,
        "voice": VOICE,
        "voice_id": "expr-voice-5-f",
        "sample_rate_hz": 24000,
        "format": "OGG Vorbis, mono",
        "clips": ordered,
    }
    MANIFEST.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(f"Done: generated={generated}, reused={skipped}, clips={len(ordered)}")
    print(f"Audio folder: {OUTPUT}")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (RuntimeError, subprocess.CalledProcessError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        raise SystemExit(1)
