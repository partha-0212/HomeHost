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
  "$ROOT/remote-access/android/RemoteCapabilityPolicyTest.java" \
  "$ROOT/remote-access/android/RemoteCommandEnvelope.java" \
  "$ROOT/remote-access/android/RemoteCommandReplayGuard.java" \
  "$ROOT/remote-access/android/RemoteCommandAuthorizer.java" \
  "$ROOT/remote-access/android/RemoteCommandEnvelopeTest.java" \
  "$ROOT/remote-access/android/RemoteCommandAuthorizerTest.java" \
  "$ROOT/remote-access/android/FileTransferChunkCodec.java" \
  "$ROOT/remote-access/android/ResumableFileReceiver.java" \
  "$ROOT/remote-access/android/ResumableFileSender.java" \
  "$ROOT/remote-access/android/FileTransferReceipt.java" \
  "$ROOT/remote-access/android/FileTransferReceiptTest.java" \
  "$ROOT/remote-access/android/FileTransferChunkCodecTest.java" \
  "$ROOT/remote-access/android/ResumableFileReceiverTest.java" \
  "$ROOT/remote-access/android/ResumableFileSenderTest.java"

java -cp "$TMP" com.mochihub.remote.P256KeyValidatorTest
java -cp "$TMP" com.mochihub.remote.PairingTranscriptTest
java -cp "$TMP" com.mochihub.remote.PairingQrPayloadTest
java -cp "$TMP" com.mochihub.remote.MutualPairingHandshakeTest
java -cp "$TMP" com.mochihub.remote.RemoteCapabilityPolicyTest
java -cp "$TMP" com.mochihub.remote.RemoteCommandEnvelopeTest
java -cp "$TMP" com.mochihub.remote.RemoteCommandAuthorizerTest
java -cp "$TMP" com.mochihub.remote.FileTransferChunkCodecTest
java -cp "$TMP" com.mochihub.remote.ResumableFileReceiverTest
java -cp "$TMP" com.mochihub.remote.ResumableFileSenderTest
java -cp "$TMP" com.mochihub.remote.FileTransferReceiptTest
