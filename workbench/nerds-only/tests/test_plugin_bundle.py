#!/usr/bin/env python3
"""Regression tests for Nerds Only .hhplugin creation and trust verification."""
from __future__ import annotations

import base64
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import zipfile

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey

ROOT = Path(__file__).resolve().parents[1]
BUILDER = ROOT / "scripts" / "build-plugin-bundle.py"
VALIDATOR = ROOT / "scripts" / "validate-plugin-bundle.py"
BUNDLE_JS = ROOT / "bundle" / "scripts" / "app.js"
NOTES_FIXTURE = ROOT / "tests" / "fixtures" / "notes-list-availability.json"


class PluginBundleTests(unittest.TestCase):
    def setUp(self) -> None:
        self.temp = tempfile.TemporaryDirectory()
        self.work = Path(self.temp.name)
        self.private_key_path = self.work / "release-private.pem"
        self.public_key_path = self.work / "release-public.pem"
        self.private_key = Ed25519PrivateKey.generate()
        self.private_key_path.write_bytes(self.private_key.private_bytes(
            encoding=serialization.Encoding.PEM,
            format=serialization.PrivateFormat.PKCS8,
            encryption_algorithm=serialization.NoEncryption(),
        ))
        self.public_key_path.write_bytes(self.private_key.public_key().public_bytes(
            encoding=serialization.Encoding.PEM,
            format=serialization.PublicFormat.SubjectPublicKeyInfo,
        ))
        self.release_archive = self.work / "nerds-only-release.hhplugin"
        self.dev_archive = self.work / "nerds-only-preview.hhplugin"

    def tearDown(self) -> None:
        self.temp.cleanup()

    def run_command(self, *args: str) -> subprocess.CompletedProcess[str]:
        return subprocess.run(
            [sys.executable, *args],
            cwd=ROOT.parent.parent,
            check=False,
            capture_output=True,
            text=True,
        )

    def build_release(self) -> None:
        result = self.run_command(
            str(BUILDER),
            "--private-key", str(self.private_key_path),
            "--key-id", "test-release-key",
            "--output", str(self.release_archive),
        )
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def validate_release(self, archive: Path, key_path: Path | None = None,
                         key_id: str | None = "test-release-key") -> subprocess.CompletedProcess[str]:
        args = [str(VALIDATOR), "--archive", str(archive)]
        if key_path is not None:
            args += ["--trusted-key", str(key_path)]
        if key_id is not None:
            args += ["--trusted-key-id", key_id]
        return self.run_command(*args)

    def test_systems_notes_feed_reads_nested_report_availability(self) -> None:
        app_js = BUNDLE_JS.read_text(encoding="utf-8")
        self.assertIn("function notesAvailability(noteListResult)", app_js)
        self.assertIn("noteListResult && noteListResult.notes", app_js)
        self.assertIn("return notesReport && notesReport.availability || \"UNKNOWN\";", app_js)
        self.assertIn("const notes = notesAvailability(state.notes);", app_js)
        self.assertIn('notes: { availability: "UNAVAILABLE", detail: error.message }', app_js)
        self.assertNotIn("state.notes && state.notes.availability", app_js)

        cases = json.loads(NOTES_FIXTURE.read_text(encoding="utf-8"))
        self.assertEqual(
            {case["expected_availability"] for case in cases},
            {"CURRENT", "STALE", "UNAVAILABLE"},
        )
        for case in cases:
            with self.subTest(case=case["name"]):
                report = case["response"]["notes"]
                self.assertEqual(report["availability"], case["expected_availability"])
                self.assertNotIn("availability", case["response"])
                if case["expected_availability"] == "UNAVAILABLE":
                    self.assertNotIn("value", report)

    def test_signed_release_verifies_with_pinned_key(self) -> None:
        self.build_release()
        result = self.validate_release(self.release_archive, self.public_key_path)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("validation passed", result.stdout)

    def test_signed_release_fails_closed_without_trust_anchor(self) -> None:
        self.build_release()
        result = self.validate_release(self.release_archive, None, None)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("trusted", result.stdout.lower())

    def test_signed_release_rejects_wrong_pinned_public_key(self) -> None:
        self.build_release()
        wrong_private = Ed25519PrivateKey.generate()
        wrong_public_path = self.work / "wrong-public.pem"
        wrong_public_path.write_bytes(wrong_private.public_key().public_bytes(
            encoding=serialization.Encoding.PEM,
            format=serialization.PublicFormat.SubjectPublicKeyInfo,
        ))
        result = self.validate_release(self.release_archive, wrong_public_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("signature verification failed", result.stdout.lower())

    def test_signed_release_rejects_tampered_signature(self) -> None:
        self.build_release()
        tampered = self.work / "tampered-signature.hhplugin"
        with zipfile.ZipFile(self.release_archive, "r") as source, zipfile.ZipFile(
            tampered, "w", compression=zipfile.ZIP_DEFLATED
        ) as target:
            for info in source.infolist():
                data = source.read(info.filename)
                if info.filename == "META-INF/signature.json":
                    signature_info = json.loads(data.decode("utf-8"))
                    raw = bytearray(base64.b64decode(signature_info["signatureBase64"]))
                    raw[0] ^= 0x01
                    signature_info["signatureBase64"] = base64.b64encode(raw).decode("ascii")
                    data = (json.dumps(signature_info, sort_keys=True,
                                       separators=(",", ":")) + "\n").encode("utf-8")
                target.writestr(info, data)
        result = self.validate_release(tampered, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("signature verification failed", result.stdout.lower())

    def test_signed_release_rejects_payload_tampering(self) -> None:
        self.build_release()
        tampered = self.work / "tampered-payload.hhplugin"
        with zipfile.ZipFile(self.release_archive, "r") as source, zipfile.ZipFile(
            tampered, "w", compression=zipfile.ZIP_DEFLATED
        ) as target:
            for info in source.infolist():
                data = source.read(info.filename)
                if info.filename == "index.html":
                    data += b"<!-- tampered -->"
                target.writestr(info, data)
        result = self.validate_release(tampered, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("hashes do not match", result.stdout.lower())

    def test_unsigned_development_preview_is_explicitly_valid_for_ci(self) -> None:
        result = self.run_command(
            str(BUILDER), "--dev-unsigned", "--output", str(self.dev_archive)
        )
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        checked = self.run_command(
            str(VALIDATOR), "--archive", str(self.dev_archive)
        )
        self.assertEqual(checked.returncode, 0, checked.stdout + checked.stderr)
        with zipfile.ZipFile(self.dev_archive, "r") as archive:
            manifest = json.loads(archive.read("manifest.json").decode("utf-8"))
            names = archive.namelist()
        self.assertEqual(manifest["distribution"], "development_preview")
        self.assertEqual(manifest["signatureAlgorithm"], "NONE")
        self.assertNotIn("META-INF/signature.json", names)


if __name__ == "__main__":
    unittest.main()
