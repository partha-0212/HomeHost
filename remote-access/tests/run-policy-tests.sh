#!/usr/bin/env sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT INT TERM
javac -d "$TMP" \
  "$ROOT/remote-access/android/RemoteCapabilityPolicy.java" \
  "$ROOT/remote-access/android/RemoteCapabilityPolicyTest.java"
java -cp "$TMP" com.mochihub.remote.RemoteCapabilityPolicyTest
