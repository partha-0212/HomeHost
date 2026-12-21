#!/usr/bin/env python3
"""Regression tests for Nerds Only .hhplugin creation and trust verification."""
from __future__ import annotations

import base64
import json
import os
import re
from pathlib import Path
import shutil
import stat
import struct
import subprocess
import sys
import tempfile
import unittest
import warnings
import zipfile

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey

ROOT = Path(__file__).resolve().parents[1]
BUILDER = ROOT / "scripts" / "build-plugin-bundle.py"
VALIDATOR = ROOT / "scripts" / "validate-plugin-bundle.py"
BUNDLE_JS = ROOT / "bundle" / "scripts" / "app.js"
NOTES_FIXTURE = ROOT / "tests" / "fixtures" / "notes-list-availability.json"
JS_CLIENT_TEST = ROOT / "tests" / "test-plugin-client.js"
SDK_V1_FIXTURE = ROOT / "tests" / "fixtures" / "sdk-v1-method-responses.json"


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

    def archive_rows(self, archive_path: Path) -> list[tuple[zipfile.ZipInfo, bytes]]:
        with zipfile.ZipFile(archive_path, "r") as archive:
            return [(info, archive.read(info)) for info in archive.infolist()]

    def write_archive(self, target: Path,
                      rows: list[tuple[zipfile.ZipInfo, bytes]],
                      extras: list[tuple[zipfile.ZipInfo, bytes]] | None = None) -> None:
        with warnings.catch_warnings():
            warnings.simplefilter("ignore", UserWarning)
            with zipfile.ZipFile(target, "w", compression=zipfile.ZIP_DEFLATED) as archive:
                for info, data in rows:
                    archive.writestr(info, data)
                for info, data in (extras or []):
                    archive.writestr(info, data)

    @staticmethod
    def new_zip_info(name: str, mode: int | None = None,
                     compression: int = zipfile.ZIP_DEFLATED) -> zipfile.ZipInfo:
        info = zipfile.ZipInfo(name)
        info.compress_type = compression
        info.create_system = 3
        info.external_attr = (mode if mode is not None else (stat.S_IFREG | 0o644)) << 16
        return info

    def archive_with_extra(self, name: str, data: bytes,
                           target_name: str = "hostile.hhplugin",
                           mode: int | None = None) -> Path:
        target = self.work / target_name
        rows = self.archive_rows(self.release_archive)
        extra = (self.new_zip_info(name, mode), data)
        self.write_archive(target, rows, [extra])
        return target

    def mark_zip_member_encrypted(self, archive_path: Path, member_name: str) -> None:
        """Set the ZIP general-purpose encryption bit in both local and central headers."""
        raw = bytearray(archive_path.read_bytes())
        with zipfile.ZipFile(archive_path, "r") as archive:
            local_offset = archive.getinfo(member_name).header_offset

        local_flags = struct.unpack_from("<H", raw, local_offset + 6)[0]
        struct.pack_into("<H", raw, local_offset + 6, local_flags | 0x1)

        cursor = 0
        central_found = False
        while True:
            central_offset = raw.find(b"PK\x01\x02", cursor)
            if central_offset < 0:
                break
            filename_length = struct.unpack_from("<H", raw, central_offset + 28)[0]
            extra_length = struct.unpack_from("<H", raw, central_offset + 30)[0]
            comment_length = struct.unpack_from("<H", raw, central_offset + 32)[0]
            filename_start = central_offset + 46
            filename = bytes(raw[filename_start:filename_start + filename_length]).decode("utf-8")
            if filename == member_name:
                central_flags = struct.unpack_from("<H", raw, central_offset + 8)[0]
                struct.pack_into("<H", raw, central_offset + 8, central_flags | 0x1)
                central_found = True
                break
            cursor = filename_start + filename_length + extra_length + comment_length
        self.assertTrue(central_found, f"central directory entry not found: {member_name}")
        archive_path.write_bytes(raw)

    def write_resigned_manifest_variant(self, target: Path, mutation) -> None:
        """Create a correctly signed test archive after changing manifest semantics."""
        rows = self.archive_rows(self.release_archive)
        updated_rows: list[tuple[zipfile.ZipInfo, bytes]] = []
        manifest_bytes = b""
        for info, data in rows:
            if info.filename == "manifest.json":
                manifest = json.loads(data.decode("utf-8"))
                mutation(manifest)
                manifest_bytes = (
                    json.dumps(manifest, ensure_ascii=False, sort_keys=True,
                               separators=(",", ":")) + "\n"
                ).encode("utf-8")
                data = manifest_bytes
            elif info.filename == "META-INF/signature.json":
                signature = self.private_key.sign(manifest_bytes)
                data = (
                    json.dumps({
                        "algorithm": "Ed25519",
                        "keyId": "test-release-key",
                        "signatureBase64": base64.b64encode(signature).decode("ascii"),
                    }, sort_keys=True, separators=(",", ":")) + "\n"
                ).encode("utf-8")
            updated_rows.append((info, data))
        self.write_archive(target, updated_rows)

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
        self.assertIn('notes: { availability: "UNAVAILABLE", source: "host", detail: error.message }', app_js)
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

    def test_theme_contrast_focus_touch_targets_and_motion_preferences(self) -> None:
        css = (ROOT / "bundle" / "styles" / "app.css").read_text(encoding="utf-8")
        html = (ROOT / "bundle" / "index.html").read_text(encoding="utf-8")
        app_js = BUNDLE_JS.read_text(encoding="utf-8")
        self.assertGreaterEqual(html.count('aria-hidden="true"'), 6)
        self.assertIn('aria-current="page"', html)
        self.assertIn('setAttribute("aria-current", isCurrentPage ? "page" : "false")', app_js)
        root_match = re.search(r":root\s*\{(.*?)\}", css, flags=re.DOTALL)
        mochi_match = re.search(
            r'body\[data-theme="mochi"\]\s*\{(.*?)\}',
            css,
            flags=re.DOTALL,
        )
        self.assertIsNotNone(root_match)
        self.assertIsNotNone(mochi_match)

        def variables(block: str) -> dict[str, str]:
            return dict(re.findall(r"(--[a-z0-9-]+):\s*(#[0-9a-fA-F]{6})", block))

        colors = variables(root_match.group(1))
        colors.update(variables(mochi_match.group(1)))

        def relative_luminance(hex_color: str) -> float:
            channels = [
                int(hex_color[index:index + 2], 16) / 255.0
                for index in (1, 3, 5)
            ]
            linear = [
                channel / 12.92 if channel <= 0.04045
                else ((channel + 0.055) / 1.055) ** 2.4
                for channel in channels
            ]
            return sum(channel * weight for channel, weight in zip(
                linear, (0.2126, 0.7152, 0.0722)
            ))

        def contrast(foreground: str, background: str) -> float:
            first, second = sorted(
                (relative_luminance(foreground), relative_luminance(background)),
                reverse=True,
            )
            return (first + 0.05) / (second + 0.05)

        for token in ("--muted", "--accent", "--accent-2"):
            with self.subTest(color=token):
                ratio = contrast(colors[token], colors["--bg"])
                self.assertGreaterEqual(ratio, 4.5, f"{token} contrast is only {ratio:.2f}:1")

        for selector, requirement in (
            (".theme-switch button {", "min-height: 44px"),
            (".lock-now {", "min-height: 44px"),
            (".eye-button {", "min-width: 44px"),
            (".eye-button {", "height: 44px"),
            (".action-button {", "min-height: 44px"),
        ):
            start = css.find(selector)
            self.assertGreaterEqual(start, 0, f"Missing CSS selector {selector}")
            end = css.find("}", start)
            self.assertIn(requirement, css[start:end + 1])

        for required in (
            "button:focus-visible",
            ".key-wrap input:focus-visible",
            "@media (prefers-reduced-motion: reduce)",
            "@media (prefers-contrast: more)",
            "@media (forced-colors: active)",
        ):
            self.assertIn(required, css)

    def test_sdk_v1_method_response_vectors_match_frozen_contract(self) -> None:
        fixture = json.loads(SDK_V1_FIXTURE.read_text(encoding="utf-8"))
        expected_methods = {
            "security.unlock", "security.lock", "deviceStatus.getSnapshot",
            "notes.list", "notes.read", "capabilities.get",
        }
        vectors = fixture["methodVectors"]
        self.assertEqual({item["method"] for item in vectors}, expected_methods)
        self.assertEqual(len(vectors), len(expected_methods))

        request = fixture["requestEnvelope"]
        self.assertEqual(set(request), {"apiVersion", "requestId", "method", "payload"})
        self.assertEqual(request["apiVersion"], 1)
        self.assertIsInstance(request["requestId"], str)
        self.assertIsInstance(request["payload"], dict)

        for vector in vectors:
            response = vector["response"]
            with self.subTest(method=vector["method"]):
                self.assertEqual(set(response), {"requestId", "ok", "data"})
                self.assertIs(response["ok"], True)
                self.assertIsInstance(response["requestId"], str)
                data = response["data"]
                if vector["method"] == "security.unlock":
                    self.assertEqual(data, {"unlocked": True})
                elif vector["method"] == "security.lock":
                    self.assertEqual(data, {"locked": True})
                elif vector["method"] == "deviceStatus.getSnapshot":
                    self.assertIn("availability", data)
                    self.assertIn("devices", data)
                elif vector["method"] == "notes.list":
                    self.assertEqual(set(data), {"notes", "selected_source_count"})
                    self.assertIn("availability", data["notes"])
                    self.assertIn("availability", data["selected_source_count"])
                elif vector["method"] == "notes.read":
                    self.assertEqual(data["noteId"], "opaque-note-fixture-001")
                    self.assertEqual(data["availability"], "CURRENT")
                    self.assertIsInstance(data["text"], str)
                elif vector["method"] == "capabilities.get":
                    self.assertIsInstance(data["capabilities"], list)

        non_current = fixture["nonCurrentReports"]
        self.assertEqual(
            {item["availability"] for item in non_current},
            {"STALE", "UNAVAILABLE", "NOT_AUTHORIZED", "UNKNOWN", "ERROR"},
        )
        for report in non_current:
            self.assertEqual(
                "value" in report,
                report["expectedHasValue"],
                report["availability"],
            )
        denied_note = fixture["nonCurrentNoteRead"]["data"]
        self.assertEqual(denied_note["availability"], "NOT_AUTHORIZED")
        self.assertNotIn("text", denied_note)
        self.assertFalse(fixture["errorResponse"]["ok"])
        self.assertEqual(
            set(fixture["errorResponse"]),
            {"requestId", "ok", "code", "message"},
        )

    def test_javascript_bridge_message_and_lock_lifecycle(self) -> None:
        node = shutil.which("node")
        if node is None:
            self.skipTest("Node.js is not available in this environment.")
        result = subprocess.run(
            [node, str(JS_CLIENT_TEST)],
            cwd=ROOT.parent.parent,
            check=False,
            capture_output=True,
            text=True,
        )
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("JavaScript bridge tests passed", result.stdout)

    def test_bridge_source_has_only_the_frozen_six_method_allowlist(self) -> None:
        app_js = BUNDLE_JS.read_text(encoding="utf-8")
        methods = (
            "security.unlock", "security.lock", "deviceStatus.getSnapshot",
            "notes.list", "notes.read", "capabilities.get",
        )
        self.assertIn("const METHOD_ALLOWLIST = Object.freeze([", app_js)
        for method in methods:
            self.assertIn('"' + method + '"', app_js)
        self.assertIn("typeof serialized !== \"string\"", app_js)
        self.assertIn("MAX_REQUEST_CHARS = 16384", app_js)
        self.assertIn("MAX_RESPONSE_CHARS = 65536", app_js)
        self.assertIn("clearPendingRequests(\"Workspace locked.\")", app_js)
        self.assertIn("item.generation !== sessionGeneration", app_js)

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

        production_check = self.run_command(
            str(VALIDATOR), "--archive", str(self.dev_archive), "--require-signed-release"
        )
        self.assertNotEqual(production_check.returncode, 0)
        self.assertIn("requires a signed_release", production_check.stdout)

    def test_signed_release_rejects_missing_signature_entry(self) -> None:
        self.build_release()
        target = self.work / "missing-signature.hhplugin"
        rows = [(info, data) for info, data in self.archive_rows(self.release_archive)
                if info.filename != "META-INF/signature.json"]
        self.write_archive(target, rows)
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("missing", result.stdout.lower())

    def test_signed_release_rejects_wrong_pinned_key_id(self) -> None:
        self.build_release()
        result = self.validate_release(
            self.release_archive, self.public_key_path, "different-release-key"
        )
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("trusted key id", result.stdout.lower())

    def test_signed_release_rejects_tampered_manifest(self) -> None:
        self.build_release()
        target = self.work / "tampered-manifest.hhplugin"
        rows = self.archive_rows(self.release_archive)
        updated_rows = []
        for info, data in rows:
            if info.filename == "manifest.json":
                manifest = json.loads(data.decode("utf-8"))
                manifest["pluginVersion"] = "1.0.1"
                data = (json.dumps(manifest, ensure_ascii=False, sort_keys=True,
                                   separators=(",", ":")) + "\n").encode("utf-8")
            updated_rows.append((info, data))
        self.write_archive(target, updated_rows)
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("signature verification failed", result.stdout.lower())

    def test_signed_release_rejects_noncanonical_manifest(self) -> None:
        self.build_release()
        target = self.work / "noncanonical-manifest.hhplugin"
        rows = self.archive_rows(self.release_archive)
        updated_rows = []
        for info, data in rows:
            if info.filename == "manifest.json":
                manifest = json.loads(data.decode("utf-8"))
                data = (json.dumps(manifest, ensure_ascii=False, indent=2) + "\n").encode("utf-8")
            updated_rows.append((info, data))
        self.write_archive(target, updated_rows)
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("not canonical", result.stdout.lower())

    def test_signed_release_rejects_malformed_signature_json(self) -> None:
        self.build_release()
        target = self.work / "malformed-signature.hhplugin"
        rows = self.archive_rows(self.release_archive)
        updated_rows = [
            (info, b"not-json") if info.filename == "META-INF/signature.json" else (info, data)
            for info, data in rows
        ]
        self.write_archive(target, updated_rows)
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("signature metadata is malformed", result.stdout.lower())

    def test_signed_release_rejects_non_object_signature_json(self) -> None:
        self.build_release()
        target = self.work / "signature-array.hhplugin"
        rows = self.archive_rows(self.release_archive)
        updated_rows = [
            (info, b"[]\n") if info.filename == "META-INF/signature.json" else (info, data)
            for info, data in rows
        ]
        self.write_archive(target, updated_rows)
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("must be a json object", result.stdout.lower())

    def test_signed_release_rejects_duplicate_zip_entry(self) -> None:
        self.build_release()
        target = self.archive_with_extra("index.html", b"duplicate-entry", "duplicate-entry.hhplugin")
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("duplicate file paths", result.stdout.lower())

    def test_signed_release_rejects_unsafe_paths(self) -> None:
        self.build_release()
        cases = [
            ("../escape.js", b"x"),
            ("/absolute.js", b"x"),
            ("folder\\\\escape.js", b"x"),
            ("C:/drive.js", b"x"),
        ]
        for index, (name, payload) in enumerate(cases):
            with self.subTest(name=name):
                target = self.archive_with_extra(
                    name, payload, f"unsafe-path-{index}.hhplugin"
                )
                result = self.validate_release(target, self.public_key_path)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("unsafe", result.stdout.lower())

    def test_signed_release_rejects_case_and_file_directory_path_collisions(self) -> None:
        self.build_release()
        case_target = self.archive_with_extra(
            "Styles/app.css", b"alias", "case-collision.hhplugin"
        )
        case_result = self.validate_release(case_target, self.public_key_path)
        self.assertNotEqual(case_result.returncode, 0)
        self.assertIn("collide", case_result.stdout.lower())

        prefix_target = self.archive_with_extra(
            "styles", b"parent-file", "prefix-collision.hhplugin"
        )
        prefix_result = self.validate_release(prefix_target, self.public_key_path)
        self.assertNotEqual(prefix_result.returncode, 0)
        self.assertIn("conflicts with a child path", prefix_result.stdout.lower())

    def test_signed_release_rejects_too_many_entries(self) -> None:
        self.build_release()
        rows = self.archive_rows(self.release_archive)
        extras = [
            (self.new_zip_info(f"extra-{index}.txt"), b"x")
            for index in range(125)
        ]
        target = self.work / "too-many-entries.hhplugin"
        self.write_archive(target, rows, extras)
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("too many entries", result.stdout.lower())

    def test_signed_release_rejects_oversized_payload_file(self) -> None:
        self.build_release()
        target = self.archive_with_extra(
            "oversized.txt", os.urandom(5 * 1024 * 1024 + 1),
            "oversized-payload.hhplugin"
        )
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("exceeds its size limit", result.stdout.lower())

    def test_signed_release_rejects_extreme_compression_ratio(self) -> None:
        self.build_release()
        target = self.archive_with_extra(
            "compression-ratio.txt", b"A" * 200_000,
            "compression-ratio.hhplugin"
        )
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("compression ratio is too high", result.stdout.lower())

    def test_signed_release_rejects_encrypted_zip_entries(self) -> None:
        self.build_release()
        target = self.work / "encrypted-entry.hhplugin"
        self.write_archive(target, self.archive_rows(self.release_archive))
        self.mark_zip_member_encrypted(target, "index.html")
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("encrypted zip entries are not allowed", result.stdout.lower())

    def test_signed_release_rejects_total_uncompressed_payload_over_limit(self) -> None:
        self.build_release()
        rows = self.archive_rows(self.release_archive)
        payload_size = 4 * 1024 * 1024 + 1
        extras = [
            (self.new_zip_info(f"bulk-{index}.txt"), os.urandom(payload_size))
            for index in range(5)
        ]
        target = self.work / "total-expansion.hhplugin"
        self.write_archive(target, rows, extras)
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("archive exceeds 20 mib total uncompressed payload", result.stdout.lower())

    def test_signed_release_rejects_symlink_entries(self) -> None:
        self.build_release()
        target = self.archive_with_extra(
            "payload-link", b"index.html",
            "symlink-entry.hhplugin",
            (stat.S_IFLNK | 0o777)
        )
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("non-regular", result.stdout.lower())

    def test_signed_release_rejects_native_and_executable_payloads(self) -> None:
        self.build_release()
        rows = self.archive_rows(self.release_archive)
        extras = [
            (self.new_zip_info("payload.apk"), b"apk"),
            (self.new_zip_info("payload.dex"), b"dex"),
            (self.new_zip_info("payload.so"), b"native"),
            (self.new_zip_info("payload.exe"), b"exe"),
        ]
        target = self.work / "forbidden-payload.hhplugin"
        self.write_archive(target, rows, extras)
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("executable/native code", result.stdout.lower())

    def test_signed_release_rejects_unlisted_extra_file(self) -> None:
        self.build_release()
        target = self.archive_with_extra(
            "unlisted.txt", b"unexpected",
            "unlisted-payload.hhplugin"
        )
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("archive payload inventory does not match manifest", result.stdout.lower())

    def test_signed_release_rejects_missing_payload_file(self) -> None:
        self.build_release()
        target = self.work / "missing-payload-file.hhplugin"
        rows = [
            (info, data) for info, data in self.archive_rows(self.release_archive)
            if info.filename != "styles/fonts.css"
        ]
        self.write_archive(target, rows)
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("missing=['styles/fonts.css']", result.stdout.lower())

    def test_signed_release_rejects_unsupported_host_api_version(self) -> None:
        self.build_release()
        target = self.work / "unsupported-host-api.hhplugin"
        self.write_resigned_manifest_variant(
            target, lambda manifest: manifest.update({"hostApiVersion": 2})
        )
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("archive host api version must be 1", result.stdout.lower())

    def test_signed_release_rejects_non_object_manifest(self) -> None:
        self.build_release()
        target = self.work / "manifest-array.hhplugin"
        rows = self.archive_rows(self.release_archive)
        updated_rows = [
            (info, b"[]\n") if info.filename == "manifest.json" else (info, data)
            for info, data in rows
        ]
        self.write_archive(target, updated_rows)
        result = self.validate_release(target, self.public_key_path)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("must be a json object", result.stdout.lower())


if __name__ == "__main__":
    unittest.main()
