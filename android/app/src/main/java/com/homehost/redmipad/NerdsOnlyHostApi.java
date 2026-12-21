package com.homehost.redmipad;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Strict allow-listed implementation of Nerds Only host API v1.
 * Runtime data sources are deliberately unavailable until their native
 * permission/account providers are connected.
 */
public final class NerdsOnlyHostApi {
    public interface SafetyKeyChecker {
        boolean verify(char[] candidate);
    }

    private static final Set<String> SUPPORTED_METHODS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "security.unlock",
                    "security.lock",
                    "deviceStatus.getSnapshot",
                    "notes.list",
                    "notes.read",
                    "capabilities.get")));
    private static final int API_VERSION = 1;
    private static final int MAX_MESSAGE_CHARS = 64 * 1024;
    private static final int MAX_REQUEST_ID_CHARS = 128;
    private static final int MAX_NOTE_ID_CHARS = 256;
    private static final Pattern REQUEST_ID =
            Pattern.compile("[A-Za-z0-9_-]{1,128}");
    private static final String SOURCE = "HomeHost core";
    private static final String UNAVAILABLE_DETAIL =
            "This capability is not connected to an authorised native data source in this build.";

    private final SafetyKeyChecker safetyKeyChecker;
    private boolean unlocked;

    public NerdsOnlyHostApi(SafetyKeyChecker safetyKeyChecker) {
        this.safetyKeyChecker = safetyKeyChecker;
    }

    public synchronized String dispatch(String rawMessage) {
        String requestId = "";
        try {
            if (rawMessage == null || rawMessage.length() == 0
                    || rawMessage.length() > MAX_MESSAGE_CHARS) {
                return failure(requestId, "INVALID_REQUEST", "The request could not be processed.");
            }

            JSONTokener tokener = new JSONTokener(rawMessage);
            Object parsed = tokener.nextValue();
            if (!(parsed instanceof JSONObject) || tokener.nextClean() != 0) {
                return failure(requestId, "INVALID_REQUEST", "The request could not be processed.");
            }
            JSONObject request = (JSONObject) parsed;
            Object requestIdValue = request.opt("requestId");
            Object apiVersionValue = request.opt("apiVersion");
            Object methodValue = request.opt("method");
            requestId = requestIdValue instanceof String ? (String) requestIdValue : "";
            if (!(requestIdValue instanceof String) || !REQUEST_ID.matcher(requestId).matches()
                    || request.length() != 4 || !(apiVersionValue instanceof Number)
                    || ((Number) apiVersionValue).doubleValue() != API_VERSION
                    || !(methodValue instanceof String) || !request.has("payload")) {
                return failure(requestId, "INVALID_REQUEST", "The request could not be processed.");
            }

            String method = (String) methodValue;
            if (!SUPPORTED_METHODS.contains(method)) {
                return failure(requestId, "METHOD_NOT_ALLOWED",
                        "HomeHost does not allow this operation.");
            }
            JSONObject payload = request.optJSONObject("payload");
            if (payload == null) {
                return failure(requestId, "INVALID_REQUEST", "The request could not be processed.");
            }

            switch (method) {
                case "security.unlock":
                    return unlock(requestId, payload);
                case "security.lock":
                    if (payload.length() != 0) return invalidPayload(requestId);
                    unlocked = false;
                    return success(requestId, new JSONObject().put("locked", true));
                case "deviceStatus.getSnapshot":
                    if (payload.length() != 0) return invalidPayload(requestId);
                    if (!unlocked) return locked(requestId);
                    return success(requestId, deviceStatusSnapshot());
                case "notes.list":
                    if (payload.length() != 0) return invalidPayload(requestId);
                    if (!unlocked) return locked(requestId);
                    return success(requestId, notesList());
                case "notes.read":
                    if (!unlocked) return locked(requestId);
                    return success(requestId, readNoteUnavailable(payload));
                case "capabilities.get":
                    if (payload.length() != 0) return invalidPayload(requestId);
                    if (!unlocked) return locked(requestId);
                    return success(requestId, capabilities());
                default:
                    return failure(requestId, "METHOD_NOT_ALLOWED",
                            "HomeHost does not allow this operation.");
            }
        } catch (JSONException | RuntimeException error) {
            return failure(requestId, "INVALID_REQUEST", "The request could not be processed.");
        }
    }

    public synchronized void lock() {
        unlocked = false;
    }

    public synchronized boolean isUnlocked() {
        return unlocked;
    }

    private String unlock(String requestId, JSONObject payload) throws JSONException {
        Object keyValue = payload.opt("safetyKey");
        if (payload.length() != 1 || !(keyValue instanceof String)) {
            return invalidPayload(requestId);
        }
        String input = (String) keyValue;
        if (input.isEmpty() || input.length() > 256 || safetyKeyChecker == null) {
            unlocked = false;
            return failure(requestId, "NOT_AUTHORIZED",
                    "The safety key could not be verified.");
        }
        char[] candidate = input.toCharArray();
        boolean accepted = false;
        try {
            accepted = safetyKeyChecker.verify(candidate);
        } finally {
            // PluginSafetyKeyVerifier also wipes this array. Wipe it here for injected
            // implementations and for every exceptional path.
            Arrays.fill(candidate, '\0');
        }
        if (!accepted) {
            unlocked = false;
            return failure(requestId, "NOT_AUTHORIZED",
                    "The safety key could not be verified.");
        }
        unlocked = true;
        return success(requestId, new JSONObject().put("unlocked", true));
    }

    private JSONObject deviceStatusSnapshot() throws JSONException {
        JSONObject devices = report();
        JSONObject snapshot = new JSONObject();
        snapshot.put("availability", "UNAVAILABLE");
        snapshot.put("devices", devices);
        return snapshot;
    }

    private JSONObject notesList() throws JSONException {
        JSONObject data = new JSONObject();
        data.put("notes", report());
        data.put("selected_source_count", report());
        return data;
    }

    private JSONObject readNoteUnavailable(JSONObject payload) throws JSONException {
        Object noteIdValue = payload.opt("noteId");
        if (payload.length() != 1 || !(noteIdValue instanceof String)) {
            throw new JSONException("The note identifier is invalid.");
        }
        String noteId = (String) noteIdValue;
        if (noteId.isEmpty() || noteId.length() > MAX_NOTE_ID_CHARS) {
            throw new JSONException("The note identifier is invalid.");
        }
        JSONObject result = new JSONObject();
        result.put("noteId", noteId);
        result.put("title", "Note unavailable");
        result.put("availability", "UNAVAILABLE");
        result.put("detail", "No owner-approved Notes source is connected in this build.");
        return result; // No text field is ever emitted for a non-CURRENT note.
    }

    private JSONObject capabilities() throws JSONException {
        JSONArray list = new JSONArray();
        addCapability(list, "device.status.read", "Read device status");
        addCapability(list, "notes.read", "Read owner-approved Notes");
        addCapability(list, "storage.status.read", "Read storage status");
        addCapability(list, "transfer.status.read", "Read transfer status");
        addCapability(list, "communications.status.read", "Read communications status");
        addCapability(list, "diagnostics.read", "Read diagnostics");
        return new JSONObject().put("capabilities", list);
    }

    private static void addCapability(JSONArray list, String id, String label)
            throws JSONException {
        list.put(new JSONObject()
                .put("id", id)
                .put("label", label)
                .put("availability", "UNAVAILABLE")
                .put("source", SOURCE)
                .put("detail", UNAVAILABLE_DETAIL));
    }

    private static JSONObject report() throws JSONException {
        return new JSONObject()
                .put("availability", "UNAVAILABLE")
                .put("source", SOURCE)
                .put("detail", UNAVAILABLE_DETAIL);
    }

    private String invalidPayload(String requestId) {
        return failure(requestId, "INVALID_REQUEST", "The request could not be processed.");
    }

    private String locked(String requestId) {
        return failure(requestId, "LOCKED", "Unlock the private workspace first.");
    }

    private static String success(String requestId, JSONObject data) throws JSONException {
        return new JSONObject()
                .put("requestId", requestId)
                .put("ok", true)
                .put("data", data)
                .toString();
    }

    private static String failure(String requestId, String code, String message) {
        try {
            return new JSONObject()
                    .put("requestId", requestId == null ? "" : requestId)
                    .put("ok", false)
                    .put("code", code)
                    .put("message", message)
                    .toString();
        } catch (JSONException impossible) {
            return "{\"requestId\":\"\",\"ok\":false,\"code\":\"INTERNAL_ERROR\",\"message\":\"The request could not be processed.\"}";
        }
    }
}
