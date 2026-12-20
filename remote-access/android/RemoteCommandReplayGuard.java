package com.mochihub.remote;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Bounded per-active-session replay guard. Sessions are invalidated on process/service
 * restart; the caller must establish a fresh signed session after a process death.
 */
public final class RemoteCommandReplayGuard {
    private static final int MAX_SESSIONS = 32;
    private static final int NONCES_PER_SESSION = 256;

    private final Map<String, Window> sessions = new HashMap<>();

    public synchronized boolean accept(RemoteCommandEnvelope envelope) {
        if (envelope == null) throw new IllegalArgumentException("Command envelope is required.");
        Window window = sessions.get(envelope.sessionId);
        if (window == null) {
            if (sessions.size() >= MAX_SESSIONS) {
                String oldest = sessions.keySet().iterator().next();
                sessions.remove(oldest);
            }
            window = new Window();
            sessions.put(envelope.sessionId, window);
        }
        String nonce = envelope.nonceBase64Url();
        if (envelope.sequence <= window.lastSequence || window.nonces.contains(nonce)) return false;
        window.lastSequence = envelope.sequence;
        window.nonces.add(nonce);
        window.order.addLast(nonce);
        while (window.order.size() > NONCES_PER_SESSION) {
            window.nonces.remove(window.order.removeFirst());
        }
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

    private static final class Window {
        long lastSequence;
        final Set<String> nonces = new HashSet<>();
        final ArrayDeque<String> order = new ArrayDeque<>();
    }
}
