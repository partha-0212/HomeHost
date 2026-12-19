# HomeHost Release 2.1.2 — scope and acceptance

## Included

- Single-owner Firebase Email/Password account.
- Native Android foreground host service on the Redmi Pad.
- Owner-enabled MANAGE_EXTERNAL_STORAGE access to shared internal storage, remote listing, uploads and streamed downloads over WebRTC DataChannels. Android-protected Android/data and Android/obb remain inaccessible; this is not root access.
- Transfer chunking, acknowledgement windows, backpressure, cancellation and byte-count checks.
- Encrypted local notification event history, captured only after Notification Access is enabled; 30-day / 3,000-record retention.
- Browser notification history viewer.
- Tablet-front-camera video and two-way audio calls when 8-hour call standby was explicitly activated in the visible tablet app.
- Cloudflare TURN fallback, generated short-lived ICE credentials, monthly egress guard at 250 decimal GB, and fail-closed behaviour on quota-verification errors.

## Explicitly not included

- Importing prior WhatsApp/Telegram/Instagram chat databases or unrestricted private app content.
- SMS in this release.
- Screen sharing or remote input.
- Silent camera/microphone activation, bypassing lock screen, or bypassing Android permissions.
- Automatic resume of interrupted multi-GB downloads. The sender streams in bounded chunks, but resumable transfers across a disconnect are not implemented in this package.
- A production guarantee of 24/7 availability. That can only be established with long-duration tests on this specific Xiaomi build and Airtel connection.

## Release acceptance checklist

1. Android CI build succeeds and APK artifact installs on Redmi Pad.
2. Firebase email/password sign-in works on tablet and second phone.
3. Tablet remains reachable for 12 hours with screen off and power connected.
4. Tablet reappears after Wi-Fi reconnect and after manual router reboot; app does not start camera/mic after boot.
5. Transfer a 20 MB file each way and verify exact size and SHA-256.
6. Transfer a 3 GB test file through a direct WebRTC route where supported; observe bounded browser memory and verify file hash.
7. When direct ICE is blocked, test Cloudflare TURN and check the displayed route and provider egress analytics.
8. Simulate analytics token failure: TURN must be removed from published ICE config and sessions must close rather than continuing relayed data.
9. Enable Notification Access, send test notifications from selected apps, and check previews/retention/lock-screen redaction.
10. Activate call standby while HomeHost is visible, then test one browser-to-tablet video/audio call on Wi-Fi and mobile data. Verify ending the call releases camera/microphone.
11. Let the 8-hour standby expire; remote calls must be rejected until locally re-enabled.
12. Verify the TURN counter disables relay at or below the configured 250 GB threshold.

A successful CI build is necessary, not sufficient. Do not label the project fully reliable until these field checks pass.
