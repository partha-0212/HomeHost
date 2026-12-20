#!/usr/bin/env sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT INT TERM

javac -d "$TMP" \
  "$ROOT/remote-access/android/P256SignatureCodec.java" \
  "$ROOT/remote-access/android/P256KeyValidator.java" \
  "$ROOT/remote-access/android/P256KeyValidatorTest.java" \
  "$ROOT/remote-access/android/PairingTranscript.java" \
  "$ROOT/remote-access/android/PairingTranscriptTest.java" \
  "$ROOT/remote-access/android/PairingQrPayload.java" \
  "$ROOT/remote-access/android/PairingQrPayloadTest.java" \
  "$ROOT/remote-access/android/PairingCrypto.java" \
  "$ROOT/remote-access/android/MutualPairingHandshake.java" \
  "$ROOT/remote-access/android/MutualPairingHandshakeTest.java" \
  "$ROOT/remote-access/android/RemoteCapabilityPolicy.java" \
  "$ROOT/remote-access/android/RemoteCapabilityPolicyTest.java"

java -cp "$TMP" com.mochihub.remote.P256KeyValidatorTest
java -cp "$TMP" com.mochihub.remote.PairingTranscriptTest
java -cp "$TMP" com.mochihub.remote.PairingQrPayloadTest
java -cp "$TMP" com.mochihub.remote.MutualPairingHandshakeTest
java -cp "$TMP" com.mochihub.remote.RemoteCapabilityPolicyTest
