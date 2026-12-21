package com.homehost.redmipad;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class NerdsOnlyHostApiTest {
    private static final String VALID_KEY = "owner-provisioned-example-key";

    private NerdsOnlyHostApi api() {
        return new NerdsOnlyHostApi(candidate -> {
            String supplied = new String(candidate);
            return VALID_KEY.equals(supplied);
        });
    }

    private String request(String requestId, String method, JSONObject payload) throws Exception {
        return new JSONObject()
                .put("apiVersion", 1)
                .put("requestId", requestId)
                .put("method", method)
                .put("payload", payload)
                .toString();
    }

    private JSONObject send(NerdsOnlyHostApi api, String requestId,
                            String method, JSONObject payload) throws Exception {
        return new JSONObject(api.dispatch(request(requestId, method, payload)));
    }

    private JSONObject unlock(NerdsOnlyHostApi api) throws Exception {
        return send(api, "test-unlock", "security.unlock",
                new JSONObject().put("safetyKey", VALID_KEY));
    }

    @Test
    public void dataMethodsAreLockedUntilNativeSafetyKeyVerificationSucceeds() throws Exception {
        NerdsOnlyHostApi api = api();
        JSONObject response = send(api, "read-before-unlock",
                "deviceStatus.getSnapshot", new JSONObject());

        assertFalse(response.getBoolean("ok"));
        assertEquals("LOCKED", response.getString("code"));
        assertFalse(api.isUnlocked());
    }

    @Test
    public void unlockReturnsOnlyBooleanAndNeverEchoesTheSafetyKey() throws Exception {
        NerdsOnlyHostApi api = api();
        JSONObject response = unlock(api);

        assertTrue(response.getBoolean("ok"));
        assertTrue(response.getJSONObject("data").getBoolean("unlocked"));
        assertFalse(response.toString().contains(VALID_KEY));
        assertTrue(api.isUnlocked());
    }

    @Test
    public void wrongSafetyKeyIsRejectedWithoutVerifierHints() throws Exception {
        NerdsOnlyHostApi api = api();
        JSONObject response = send(api, "bad-key", "security.unlock",
                new JSONObject().put("safetyKey", "wrong-key"));

        assertFalse(response.getBoolean("ok"));
        assertEquals("NOT_AUTHORIZED", response.getString("code"));
        assertTrue(response.getString("message").contains("could not be verified"));
        assertFalse(response.toString().contains("salt"));
        assertFalse(response.toString().contains("verifier"));
        assertFalse(api.isUnlocked());
    }

    @Test
    public void securityLockClearsSessionAndBlocksDataAgain() throws Exception {
        NerdsOnlyHostApi api = api();
        unlock(api);
        JSONObject locked = send(api, "lock", "security.lock", new JSONObject());
        assertTrue(locked.getBoolean("ok"));
        assertTrue(locked.getJSONObject("data").getBoolean("locked"));
        assertFalse(api.isUnlocked());

        JSONObject status = send(api, "after-lock", "capabilities.get", new JSONObject());
        assertFalse(status.getBoolean("ok"));
        assertEquals("LOCKED", status.getString("code"));
    }

    @Test
    public void securityLockRejectsUnexpectedPayloadFields() throws Exception {
        NerdsOnlyHostApi api = api();
        unlock(api);
        JSONObject rejected = send(api, "bad-lock-payload", "security.lock",
                new JSONObject().put("unexpected", true));
        assertFalse(rejected.getBoolean("ok"));
        assertEquals("INVALID_REQUEST", rejected.getString("code"));
        assertTrue(api.isUnlocked());

        JSONObject accepted = send(api, "lock", "security.lock", new JSONObject());
        assertTrue(accepted.getBoolean("ok"));
        assertFalse(api.isUnlocked());
    }

    @Test
    public void deviceAndCapabilityReportsAreExplicitlyUnavailableNotFabricated() throws Exception {
        NerdsOnlyHostApi api = api();
        unlock(api);

        JSONObject snapshot = send(api, "snapshot", "deviceStatus.getSnapshot",
                new JSONObject()).getJSONObject("data");
        assertEquals("UNAVAILABLE", snapshot.getString("availability"));
        assertEquals("UNAVAILABLE", snapshot.getJSONObject("devices").getString("availability"));
        assertFalse(snapshot.getJSONObject("devices").has("value"));

        JSONArray capabilities = send(api, "caps", "capabilities.get",
                new JSONObject()).getJSONObject("data").getJSONArray("capabilities");
        assertEquals(6, capabilities.length());
        for (int i = 0; i < capabilities.length(); i++) {
            assertEquals("UNAVAILABLE", capabilities.getJSONObject(i).getString("availability"));
            assertNotNull(capabilities.getJSONObject(i).getString("source"));
        }
    }

    @Test
    public void notesListUsesTheFrozenReportShapeAndNeverContainsBodies() throws Exception {
        NerdsOnlyHostApi api = api();
        unlock(api);

        JSONObject data = send(api, "notes", "notes.list",
                new JSONObject()).getJSONObject("data");
        assertEquals("UNAVAILABLE", data.getJSONObject("notes").getString("availability"));
        assertEquals("UNAVAILABLE",
                data.getJSONObject("selected_source_count").getString("availability"));
        assertFalse(data.toString().contains("text"));
    }

    @Test
    public void notesReadReturnsUnavailableWithoutInventingNoteText() throws Exception {
        NerdsOnlyHostApi api = api();
        unlock(api);

        JSONObject data = send(api, "note", "notes.read",
                new JSONObject().put("noteId", "opaque-note-id")).getJSONObject("data");
        assertEquals("opaque-note-id", data.getString("noteId"));
        assertEquals("UNAVAILABLE", data.getString("availability"));
        assertFalse(data.has("text"));
    }

    @Test
    public void unknownMethodsAreDeniedAndMalformedRequestsFailClosed() throws Exception {
        NerdsOnlyHostApi api = api();
        JSONObject unknown = send(api, "unknown", "remote.input",
                new JSONObject());
        assertFalse(unknown.getBoolean("ok"));
        assertEquals("METHOD_NOT_ALLOWED", unknown.getString("code"));

        JSONObject malformed = new JSONObject(api.dispatch("{not-json"));
        assertFalse(malformed.getBoolean("ok"));
        assertEquals("INVALID_REQUEST", malformed.getString("code"));
    }

    @Test
    public void requestEnvelopeRejectsUnexpectedFieldsAndWrongApiVersion() throws Exception {
        NerdsOnlyHostApi api = api();
        JSONObject extra = new JSONObject(request("extra", "security.lock",
                new JSONObject())).put("hostCommand", "run-anything");
        JSONObject extraResult = new JSONObject(api.dispatch(extra.toString()));
        assertFalse(extraResult.getBoolean("ok"));
        assertEquals("INVALID_REQUEST", extraResult.getString("code"));

        JSONObject version = new JSONObject(request("version", "security.lock",
                new JSONObject())).put("apiVersion", 2);
        JSONObject versionResult = new JSONObject(api.dispatch(version.toString()));
        assertFalse(versionResult.getBoolean("ok"));
        assertEquals("INVALID_REQUEST", versionResult.getString("code"));
    }
}
