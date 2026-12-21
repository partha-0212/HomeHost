# Nerds Only plugin contract v1

This document is the implementation contract shared by the HomeHost games app and the separately installed Nerds Only companion.

## Package identities

| Role | Android package |
|---|---|
| HomeHost games app | `com.homehost.redmipad` |
| Nerds Only plugin | `com.homehost.nerdsonly.plugin` |

The HomeHost app detects installation with `PackageManager.getLaunchIntentForPackage("com.homehost.nerdsonly.plugin")`. A non-null launcher Intent means the plugin is installed and launchable. A null result means show an install/unavailable state; do not attempt to resolve private Activities or install silently.

The plugin opens the host using `getLaunchIntentForPackage("com.homehost.redmipad")`. It does not target HomeHost's non-exported `MainActivity`.

## Host-owned provider

Authority: `com.homehost.redmipad.nerdsonly.bridge`

Permission: `com.homehost.redmipad.permission.READ_NERDS_ONLY_STATUS`

The HomeHost host app owns the provider. The provider manifest entry must:
- be exported for the separate package to query it;
- use `android:readPermission="com.homehost.redmipad.permission.READ_NERDS_ONLY_STATUS"`;
- reject insert/update/delete and all mutating calls;
- expose no endpoint for remote commands, sensor activation, pairing approval, camera, microphone or file writes.

The host must declare the custom permission with `android:protectionLevel="signature"`. The release plugin and host must use the same trusted signing certificate. The debug workflows use independent ephemeral signing and therefore cannot prove this cross-app permission works.

## Protocol v1 endpoints

All provider responses are read-only and account scoped.

### `content://com.homehost.redmipad.nerdsonly.bridge/v1/capabilities`

Returns one row with:
- `protocol_version`: integer, must equal 1;
- `account_state`: `SIGNED_IN`, `SIGNED_OUT`, or `UNKNOWN`;
- `status_state`: one of `CURRENT`, `STALE`, `UNAVAILABLE`, `NOT_AUTHORIZED`, `UNKNOWN`, `ERROR`;
- `notes_state`: same availability vocabulary.

This is the lightweight handshake endpoint. It must not include account identifiers, tokens, private note text or device secrets.

### `content://com.homehost.redmipad.nerdsonly.bridge/v1/status`

Returns one row:
- `protocol_version`;
- `captured_at_ms`;
- `payload_json`: serialized immutable `DeviceStatusSnapshot`.

Each field in the payload must preserve its explicit source, observation timestamp and availability. Missing values are not converted to zero, false, empty-success or ONLINE.

### `content://com.homehost.redmipad.nerdsonly.bridge/v1/notes`

Returns one row:
- `protocol_version`;
- `captured_at_ms`;
- `payload_json`: metadata-only `NotesSnapshot` (never note bodies).

The plugin may request an individual note through the read-only URI `/v1/notes/{urlEncodedNoteId}`. The host must verify that the note ID belongs to a folder grant made by the local owner and is still readable. No create, edit or delete API exists.

## Current implementation status

The plugin APK now detects:
- whether the HomeHost package is installed;
- whether the expected provider authority belongs to HomeHost;
- whether the provider is exported and uses the expected signature permission;
- whether Android granted the signature permission to this plugin;
- whether the provider answers the protocol-v1 capabilities query.

The production host provider and plugin-side snapshot deserializers are not implemented in this workbench slice. Until both are present, dashboards must continue to display unavailable/unknown. The plugin must not infer telemetry from app installation, cached Firebase data, UI state or a guessed device count.

## Security invariants

1. The plugin is presentation and read-only diagnostics only.
2. The host remains the sole authority for account authentication, device identity, Android permissions and service state.
3. The local six-digit plugin passcode is a convenience barrier, not account authentication.
4. Cross-package status access is signature protected; no permissive exported provider.
5. Provider access after sign-out returns `NOT_AUTHORIZED` and clears account-scoped cached data.
6. No camera, microphone, notification-listener, broad-storage, boot or foreground host-service permissions are added to the plugin.
7. The plugin cannot invoke hidden host Activities or privileged host services.

## Required cross-app acceptance

- Install both release APKs signed with the same release certificate.
- Verify plugin absent/present launch states from HomeHost Settings.
- Verify provider query is denied to an unrelated app and permitted to the signed plugin.
- Verify signed-out status is Not Authorized and cached records are cleared.
- Verify stale device reports remain stale and unknown fields remain unknown.
- Verify note metadata and individual note reads require the host's explicit persisted folder grant.
- Verify plugin removal does not affect HomeHost games, saves, account sign-in or game settings.
- Verify HomeHost removal leaves the plugin in a clear host-not-installed state.
