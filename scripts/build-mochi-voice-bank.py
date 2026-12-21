#!/usr/bin/env python3
"""Build the fixed, offline Mochi Kiki voice bank from the existing Java line banks.

The model is a build-time tool only. Generated Ogg/Opus clips are bundled in the
APK; the Android app never loads the TTS model or generates speech at runtime.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Iterable

ROOT = Path(__file__).resolve().parents[1]
JAVA_ROOT = ROOT / "android/app/src/main/java/com/homehost/redmipad"
MODEL_ID = "KittenML/kitten-tts-mini-0.8"
VOICE = "Kiki"
SAMPLE_RATE = 24_000
MAX_CHARS = 500
# Mochi's 4096 game uses powers of two; these are the supported spoken
# substitutions for the few authored lines containing the {value} token.
DYNAMIC_VALUES = (2, 4, 8, 16, 32, 64, 128, 256, 512, 1024, 2048, 4096)
STRING_LITERAL = re.compile(r'"((?:\\.|[^"\\])*)"')


def read_source(filename: str) -> str:
    path = JAVA_ROOT / filename
    if not path.is_file():
        raise FileNotFoundError(f"Required Mochi source is missing: {path}")
    return path.read_text(encoding="utf-8")


def extract_braced(source: str, brace_index: int) -> str:
    """Return a brace-delimited Java block, ignoring braces inside string literals."""
    if brace_index >= len(source) or source[brace_index] != "{":
        raise ValueError("Expected an opening brace while parsing a Java line bank")
    depth = 0
    in_string = False
    escaped = False
    for index in range(brace_index, len(source)):
        char = source[index]
        if in_string:
            if escaped:
                escaped = False
            elif char == "\\":
                escaped = True
            elif char == '"':
                in_string = False
            continue
        if char == '"':
            in_string = True
        elif char == "{":
            depth += 1
        elif char == "}":
            depth -= 1
            if depth == 0:
                return source[brace_index + 1:index]
    raise ValueError("Unclosed Java array while extracting Mochi dialogue")


def java_strings(block: str) -> list[str]:
    values = []
    for match in STRING_LITERAL.finditer(block):
        # Java line banks use the same simple escapes supported by JSON.
        values.append(json.loads('"' + match.group(1) + '"'))
    return values


def extract_named_array(source: str, name: str) -> list[str]:
    match = re.search(r"\b" + re.escape(name) + r"\s*=\s*\{", source)
    if not match:
        raise ValueError(f"Could not find Java string array {name}")
    brace_index = source.find("{", match.start(), match.end())
    return java_strings(extract_braced(source, brace_index))


def extract_game_arrays(source: str) -> list[str]:
    values: list[str] = []
    for match in re.finditer(r"new\s+String\s*\[\s*\]\s*\{", source):
        brace_index = source.find("{", match.start(), match.end())
        values.extend(java_strings(extract_braced(source, brace_index)))
    if not values:
        raise ValueError("No game dialogue arrays found in MochiCompanionBrain.java")
    return values


def line_id(text: str) -> str:
    return hashlib.sha256(text.encode("utf-8")).hexdigest()[:20]


def collect_lines() -> list[dict]:
    game_lines = extract_game_arrays(read_source("MochiCompanionBrain.java"))
    home_lines = extract_named_array(read_source("MochiHomeContent.java"), "COMMENTS")
    welcome_lines = extract_named_array(read_source("MochiWelcomePhrases.java"), "PHRASES")

    sources_by_text: dict[str, set[str]] = {}
    for source_name, lines in (
        ("game", game_lines),
        ("home", home_lines),
        ("startup", welcome_lines),
    ):
        for line in lines:
            if not line.strip():
                continue
            if len(line) > MAX_CHARS:
                raise ValueError(
                    f"Line exceeds the {MAX_CHARS}-character demo/model limit: {line!r}"
                )
            if "{value}" in line:
                for value in DYNAMIC_VALUES:
                    rendered = line.replace("{value}", str(value))
                    sources_by_text.setdefault(rendered, set()).add(source_name)
            else:
                sources_by_text.setdefault(line, set()).add(source_name)

    records = []
    for text in sorted(sources_by_text, key=lambda item: line_id(item)):
        records.append({
            "id": line_id(text),
            "text": text,
            "sources": sorted(sources_by_text[text]),
            "asset": line_id(text) + ".ogg",
        })
    if not records:
        raise ValueError("No Mochi voice lines were extracted")
    return records


def verify_assets(records: list[dict], output_dir: Path) -> None:
    missing = [
        output_dir / row["asset"] for row in records
        if not (output_dir / row["asset"]).is_file()
        or (output_dir / row["asset"]).stat().st_size == 0
    ]
    if missing:
        preview = "\n".join(str(path) for path in missing[:10])
        raise FileNotFoundError(
            f"{len(missing)} Kiki clips are missing or empty. First missing files:\n{preview}"
        )
    manifest = output_dir / "manifest.json"
    if not manifest.is_file():
        raise FileNotFoundError(f"Voice manifest is missing: {manifest}")
    data = json.loads(manifest.read_text(encoding="utf-8"))
    expected = {row["id"] for row in records}
    actual = {row.get("id") for row in data.get("lines", [])}
    if expected != actual:
        raise ValueError(
            f"Voice manifest does not match source line bank: "
            f"{len(expected - actual)} missing, {len(actual - expected)} stale"
        )


def generate(records: list[dict], output_dir: Path, force: bool) -> None:
    if shutil.which("ffmpeg") is None:
        raise RuntimeError("ffmpeg is required to encode the Kiki clips as Ogg/Opus")
    try:
        import soundfile as sf
        from kittentts import KittenTTS
    except ImportError as exc:
        raise RuntimeError(
            "Install the official Kitten TTS 0.8 wheel and soundfile before generation"
        ) from exc

    output_dir.mkdir(parents=True, exist_ok=True)
    print(f"Loading {MODEL_ID} with voice {VOICE} on CPU…", flush=True)
    model = KittenTTS(MODEL_ID)
    generated = 0
    skipped = 0

    for index, row in enumerate(records, start=1):
        target = output_dir / row["asset"]
        if target.is_file() and target.stat().st_size > 0 and not force:
            skipped += 1
            continue
        audio = model.generate(text=row["text"], voice=VOICE, speed=1.0)
        with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
            wav_path = Path(tmp.name)
        try:
            sf.write(str(wav_path), audio, SAMPLE_RATE, subtype="PCM_16")
            subprocess.run(
                [
                    "ffmpeg", "-nostdin", "-hide_banner", "-loglevel", "error",
                    "-y", "-i", str(wav_path), "-ac", "1", "-ar", str(SAMPLE_RATE),
                    "-c:a", "libopus", "-b:a", "48k", "-vbr", "on",
                    "-compression_level", "10", "-application", "audio",
                    str(target),
                ],
                check=True,
            )
        finally:
            wav_path.unlink(missing_ok=True)
        generated += 1
        if index == 1 or index % 25 == 0 or index == len(records):
            print(
                f"Kiki voice bank: {index}/{len(records)} processed "
                f"({generated} generated, {skipped} reused)",
                flush=True,
            )

    manifest = {
        "schema": 1,
        "engine": "Kitten TTS Mini 0.8",
        "model": MODEL_ID,
        "voice": VOICE,
        "voiceLabel": "Kiki · Playful",
        "speed": 1.0,
        "sampleRateHz": SAMPLE_RATE,
        "encoding": "Ogg/Opus, mono, 48 kbit/s",
        "modelLicense": "Apache-2.0",
        "modelPage": "https://huggingface.co/KittenML/kitten-tts-mini-0.8",
        "demoPage": "https://huggingface.co/spaces/KittenML/KittenTTS-Demo",
        "lines": records,
    }
    manifest_path = output_dir / "manifest.json"
    manifest_path.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    verify_assets(records, output_dir)
    total_bytes = sum((output_dir / row["asset"]).stat().st_size for row in records)
    print(
        f"Verified {len(records)} Kiki clips; audio payload "
        f"{total_bytes / (1024 * 1024):.2f} MiB. Model weights are not copied.",
        flush=True,
    )


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--output-dir",
        type=Path,
        default=ROOT / "android/app/src/main/assets/mochi_voice",
    )
    parser.add_argument(
        "--generate",
        action="store_true",
        help="Run Kitten TTS Mini 0.8 with Kiki and produce Ogg/Opus clips.",
    )
    parser.add_argument(
        "--verify-assets",
        action="store_true",
        help="Verify that every current authored line has a non-empty generated clip.",
    )
    parser.add_argument(
        "--force",
        action="store_true",
        help="Regenerate clips even when a matching asset already exists.",
    )
    args = parser.parse_args()

    records = collect_lines()
    counts = {
        "game": sum("game" in row["sources"] for row in records),
        "home": sum("home" in row["sources"] for row in records),
        "startup": sum("startup" in row["sources"] for row in records),
    }
    print(
        f"Extracted {len(records)} unique rendered lines from source banks "
        f"(game={counts['game']}, home={counts['home']}, startup={counts['startup']}).",
        flush=True,
    )
    if args.generate:
        generate(records, args.output_dir.resolve(), args.force)
    elif args.verify_assets:
        verify_assets(records, args.output_dir.resolve())
        print("All source lines have valid Kiki assets.", flush=True)
    else:
        print("Inventory only; pass --generate to synthesize clips.", flush=True)
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        raise SystemExit(1)
