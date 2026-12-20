package com.mochihub.remote;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Bounded per-active-session replay guard. A session is never evicted to make room for
 * another session: at capacity the caller must close an old session or reject the new one.
 * Process/service restart invalidates every active session, requiring a fresh handshake.
 */
public final class RemoteCommandReplayGuard {
    private static final int MAX_SESSIONS = 32;
    private static final int MAX_COMMANDS_PER_SESSION = 4096;

    private final Map<String, Window> sessions = new HashMap<>();

    public synchronized boolean accept(RemoteCommandEnvelope envelope) {
        if (envelope == null) throw new IllegalArgumentException("Command envelope is required.");
        Window window = sessions.get(envelope.sessionId);
        if (window == null) {
            if (sessions.size() >= MAX_SESSIONS) return false;
            window = new Window();
            sessions.put(envelope.sessionId, window);
        }
        if (window.acceptedCount >= MAX_COMMANDS_PER_SESSION) return false;
        String nonce = envelope.nonceBase64Url();
        if (envelope.sequence <= window.lastSequence || window.nonces.contains(nonce)) return false;
        window.lastSequence = envelope.sequence;
        window.acceptedCount++;
        window.nonces.add(nonce);
        return true;
    }

    public synchronized long lastSequence(String sessionId) {
        Window value = sessions.get(sessionId);
        return value == null ? 0L : value.lastSequence;
    }

    public synchronized void closeSession(String sessionId) {
        if (sessionId != null) sessions.remove(sessionId);
    }

    public synchronized void clear() {
        sessions.clear();
    }

    public synchronized int activeSessionCount() {
        return sessions.size();
    }

    private static final class Window {
        long lastSequence;
        int acceptedCount;
        final Set<String> nonces = new HashSet<>();
    }
}
