# Cloudflare TURN Credential Worker

This Worker is an issuer only. It does not relay media or files. It verifies Firebase ID tokens, checks monthly Cloudflare TURN egress and returns short-lived Cloudflare ICE credentials to an authenticated app client.

## Why this exists

Cloudflare's current Realtime TURN instructions explicitly require the permanent TURN key to stay on the backend. The existing Android CloudflareTurnManager has a migration gap: its permanent TURN key and Analytics token are stored in Android encrypted preferences. Encryption at rest is useful, but a credential that ships inside an APK or can be entered into a client is still a client-held secret. Replace that path before release.

## Setup

1. Create a Cloudflare Realtime TURN key in the Cloudflare dashboard. Prefer a newly created key whose secret begins with k1.
2. Copy worker/wrangler.toml.example to wrangler.toml and set Firebase project ID, the exact owner Firebase UID, Cloudflare account ID and exact deployed web origin. The Worker refuses every other valid Firebase account.
3. Install the worker dependencies from this directory, run `npm test` for the mocked unit suite, and run `npm run typecheck`.
4. Set these values as Wrangler secrets. OWNER_UID is an ordinary Worker variable in wrangler.toml; it is an account allowlist, not a credential:
   - TURN_KEY_ID: TURN key UID
   - TURN_KEY_API_TOKEN: TURN key secret
   - TURN_ANALYTICS_TOKEN: read-only Cloudflare Account Analytics token
5. Run Wrangler dev and test using a real Firebase ID token.
6. Deploy only after the endpoint rejects missing/expired/wrong-project tokens and refuses relay when Analytics cannot be read.
7. Configure Cloudflare account billing alerts independently.

Never put the TURN key secret, Analytics token or a generated ICE credential in Git, Android preferences, web/firebase-config.js, URL query parameters or logs.

## Endpoint

POST /turn-credentials

Headers:
- Authorization: Bearer <Firebase ID token>

The request is bodyless and does not require Content-Type. Both browser and native Android clients send only the Firebase bearer token; the Worker rejects every non-empty body. Browser CORS is restricted to ALLOWED_WEB_ORIGIN. Native Android callers may omit Origin.

Success response contains iceServers, ttlSeconds (600 seconds), expiresAt and safe relay usage metadata. The browser and native clients validate the provider label, TTL/expiry window, usage cutoff, ICE server count, URL count/scheme/length, credential field sizes and total response size before using the response. The Worker enforces the same ICE item limits and caps its serialized success response at 64 KiB. The canonical limits and cross-language capability mapping are in `../../shared/protocol-v1-contract.properties`; `web/protocol-contract.test.js` and the Java contract suite compare the adapters and implementation to it. The client must refresh credentials before expiry during long sessions (target renewal around 8 minutes) and apply the new ICE server list without interrupting a healthy connection. Cache-Control is no-store. A 429 means the 200 GB new-issuance threshold was reached. A 503 means credentials or Analytics verification were unavailable. The client must keep the direct STUN/P2P path available in both failure cases.

## Budget caveat

Cloudflare's published free allowance is 1,000 GB per month and subsequent TURN egress is $0.05/GB. This Worker stops issuing new TURN credentials at 200 GB to leave a substantial reserve. It cannot terminate an already active TURN allocation at the instant the analytics threshold is crossed; active sessions and analytics publication delay still exist. Set account-level billing alerts and do not promise a hard spend cap.

## Automated tests and validation

`npm test` compiles the Worker TypeScript source into the ignored `.test-dist/` directory and runs Node's built-in test runner. The tests use a real RS256 Firebase test JWT and a mocked Google Secure Token JWKS response, plus mocked Cloudflare Analytics and TURN endpoints. They do not require production Firebase credentials, Cloudflare secrets, a deployed Worker or live provider requests.

The suite covers issuer/audience/signature/expiry and required-claim validation, exact-origin CORS, owner UID allowlisting, the bodyless endpoint contract, missing/malformed deployment configuration, the 200 GB issuance stop, analytics truncation/errors/invalid values, malformed/overlong ICE responses, response-size limits, cache headers and sanitized provider failures. `npm run typecheck` remains a separate strict TypeScript check.

Local-only `wrangler.toml`, `.dev.vars`, `node_modules/`, `.wrangler/` and `.test-dist/` are ignored. Never place live TURN/Analytics secrets in the example config or repository.
