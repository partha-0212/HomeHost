#!/usr/bin/env python3
"""Provision a private six-digit Nerds Only PIN verifier for local Gradle builds."""

from __future__ import annotations

import argparse
import getpass
import hashlib
import os
import re
import secrets
from pathlib import Path

ITERATIONS = 210_000
SALT_BYTES = 16
PIN_PATTERN = re.compile(r"^[0-9]{6}$")
KEY_NAMES = ("nerdsOnlyPinSalt", "nerdsOnlyPinHash")


def get_pin() -> str:
    while True:
        first = getpass.getpass("Choose a new 6-digit access code: ")
        if not PIN_PATTERN.fullmatch(first):
            print("The access code must contain exactly six digits.")
            continue
        second = getpass.getpass("Enter it again: ")
        if first != second:
            print("The entries did not match. Try again.")
            continue
        return first


def update_properties_file(path: Path, salt_hex: str, hash_hex: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    existing = path.read_text(encoding="utf-8") if path.exists() else ""
    kept_lines = [
        line for line in existing.splitlines()
        if not any(line.startswith(name + "=") for name in KEY_NAMES)
    ]
    while kept_lines and not kept_lines[-1].strip():
        kept_lines.pop()

    additions = [
        f"nerdsOnlyPinSalt={salt_hex}",
        f"nerdsOnlyPinHash={hash_hex}",
    ]
    updated = "\n".join(kept_lines + additions) + "\n"
    temp_path = path.with_suffix(path.suffix + ".tmp")
    temp_path.write_text(updated, encoding="utf-8")
    try:
        os.chmod(temp_path, 0o600)
    except OSError:
        pass
    temp_path.replace(path)
    try:
        os.chmod(path, 0o600)
    except OSError:
        pass


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--path",
        type=Path,
        default=Path.home() / ".gradle" / "gradle.properties",
        help="private Gradle properties file (default: ~/.gradle/gradle.properties)",
    )
    args = parser.parse_args()

    pin = get_pin()
    salt = secrets.token_bytes(SALT_BYTES)
    verifier = hashlib.pbkdf2_hmac(
        "sha256", pin.encode("ascii"), salt, ITERATIONS, dklen=32
    )
    update_properties_file(args.path.expanduser(), salt.hex(), verifier.hex())

    print(f"PIN verifier configured in: {args.path.expanduser()}")
    print("The plaintext PIN was not saved or printed.")
    print("Keep this properties file private; do not commit it.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
