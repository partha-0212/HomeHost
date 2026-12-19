# J.A.R.V.I.S. Web Control Portal — Architecture and Extension Plan

**Status:** Future implementation goal; architecture documented, not yet built  
**Scope:** Use the existing website from a third phone to access either of the two Android phones. The portal is J.A.R.V.I.S.-themed only.

## 1. Intended experience

A third phone opens the existing HomeHost/Mochi Hub web address in its browser. The owner signs in with the same account, sees both Android phones, chooses either one and uses the capabilities that phone currently offers.

The browser is a controller client, not another Android host. It does not need a native install, does not become a paired phone, and does not offer a Cute Mode theme. The web experience is a deliberately simple J.A.R.V.I.S. command console:

1. Sign in.
2. See both phones, their names, online state and available capabilities.
3. Select either phone.
4. Use the available remote tools.
5. Return to the device list and switch to the other phone without signing out.

The first version can focus one Android target at a time. Both phones stay visible/selectable in the same browser session; two simultaneous live sessions are not required initially.

## 2. Existing foundation — preserve and extend

The current code already has the right broad client/server split and should be evolved incrementally.

### Android side

- `HostService.java` runs the device-side foreground host service.
- Each host uses the signed-in Firebase UID plus a device-specific ID.
- `WebRtcHost.java` registers the device under `users/{uid}/devices/{deviceId}`, listens for session records and handles browser-to-device WebRTC negotiation.
- The host already supports a WebRTC DataChannel path for file operations, plus WebRTC media for browser calls.
- `CloudflareTurnManager.java` provides the current STUN/TURN configuration and relay-usage safeguards.

### Browser side

- `web/index.html`, `web/styles.css` and `web/app.js` form the current static browser application.
- The browser uses Firebase Authentication with `browserSessionPersistence`.
- `web/app.js` reads `users/{uid}/devices`, lists registered device records and lets the browser select one.
- It currently exposes remote file operations, notification-history retrieval and browser-side video/audio calling through WebRTC.
- The browser creates Firebase Realtime Database signalling records and exchanges WebRTC descriptions/candidates with the selected Android host.
- The current connection flow disconnects the active target before connecting to another. The UI is therefore multi-device discoverable but one-selected-target-at-a-time.
- The current visual system is a generic blue HomeHost page. It uses tablet-specific language (for example, “Choose your tablet”) and needs a proper mobile-first redesign.

### Network / trust plane

- Firebase Authentication identifies the owner.
- Firebase Realtime Database carries device presence and signalling metadata.
- WebRTC carries file data and live audio/video whenever a direct route can be negotiated.
- STUN assists direct connectivity; the existing TURN provider is the relay fallback when needed and configured.
- Each Android phone remains responsible for its local permissions, service state and capability availability.

**Do not replace this core.** Preserve the working Firebase and WebRTC flows, then improve device neutrality, browser-session lifecycle, capability discovery, error handling and the UI. Keep credentials and provider secrets outside the public repository.

## 3. Three-endpoint model

| Endpoint | Role | Identity / trust |
|---|---|---|
| Android phone A | Device host and interactive client | Same account UID, unique Android device ID and device-local permissions |
| Android phone B | Device host and interactive client | Same account UID, different Android device ID and device-local permissions |
| Third phone browser | Remote controller | Authenticated browser session under the same account; session-only persistence by default; not enrolled as an Android host |

Phone A and phone B can continue to initiate approved sessions with each other. The web portal adds a third way to initiate supported sessions with either phone.

## 4. Device selection and capability model

- Show both registered phones at once with a neutral device name, online/offline state, last-seen time and current capabilities.
- Select either device without another login or pairing procedure. Preserve the device list as the stable home for switching targets.
- Present only capabilities actually advertised by that phone. Show a clear unavailable state for missing local permissions, inactive services, unsupported functions or an offline device.
- Do not assume both phones have the same hardware, storage, camera, microphone, Android version or permission state.
- Bind every remote action to the selected device ID and authenticated account path.

## 5. Security and permission boundaries

- Use existing Firebase account authentication and browser-session persistence as the default.
- A browser session is a controller session, not a third paired Android device. Do not silently create a new Android device identity for it.
- Provide an obvious sign-out and end active WebRTC session(s) when leaving or signing out.
- Enforce access in Firebase rules and device-side request handling; hiding a button in the web UI is not authorization.
- The browser cannot grant local Android permissions. Camera/microphone, notification access and storage access must already be granted on the phone itself.
- Home monitoring/camera access is possible only while the local owner has explicitly armed the supported service, required permissions remain granted and Android reports the service as available. Preserve foreground-service notifications and OS privacy indicators.
- Never put Firebase service credentials, TURN secrets, private data or device keys in the static website.

## 6. J.A.R.V.I.S.-only web design contract

- Use J.A.R.V.I.S. as the sole browser design system: dark instrument panels, precise technical hierarchy, restrained cyan accents, clean status indicators and purposeful scan/charge transitions.
- Do not add a Cute Mode option, theme chooser or dual-theme CSS.
- Keep the web interaction uncomplicated: one sign-in surface, a two-phone device overview, a selected-device console and a clear return-to-devices action.
- Design for narrow third-phone screens first, then adapt to desktop. Preserve readable contrast, touch targets, text scaling and reduced motion.
- Loading should use the J.A.R.V.I.S. boot/charge/ready sound language only where a meaningful operation takes long enough; no sound on every poll or spinner redraw.
- The portal should be a companion to the Android Nerds Only J.A.R.V.I.S. theme, not a pixel-for-pixel port of every native screen.

## 7. Implementation slices and acceptance

1. **Device-neutral contracts:** remove hard-coded tablet assumptions; ensure each Android phone publishes a unique display name, ID, online state, last-seen and capability state.
2. **Two-phone browser navigation:** retain both devices in one authenticated session; select either and switch without sign-out or new setup.
3. **J.A.R.V.I.S. mobile UI:** replace generic blue styling with a polished responsive J.A.R.V.I.S.-only console.
4. **Core capability coverage:** preserve existing file transfer, notification history and call flows; surface messaging, notes, monitoring and other capabilities as those Android services become available.
5. **Lifecycle and security:** test session cleanup, offline/reconnect transitions, permission-denied states, re-authentication for sensitive actions and revocation.
6. **Third-phone acceptance:** use a real third Android phone browser to sign in, see both host phones, open phone A, switch to phone B, execute currently supported actions and verify that unavailable permissions never appear as successful actions.

**Not included:** a new backend, independent browser account system, Cute Mode website, or implementation that bypasses Android permission/foreground-service rules.

## 8. Current implementation truth

The current website already demonstrates browser authentication, multiple-device discovery, remote files, notification history and browser calling for a selected Android device. It is not yet the finished two-phone J.A.R.V.I.S. portal: the page is visually generic, its copy assumes a tablet and it maintains one selected remote target at a time. The requirements above are planned work, not shipped features.
