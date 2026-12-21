package com.mochihub.remote;

import java.net.HttpURLConnection;
import java.net.URL;

/** Pure-Java regression for the native Worker's bodyless POST request contract. */
public final class TurnWorkerHttpRequestTest {
    public static void main(String[] args) throws Exception {
        FakeConnection connection = new FakeConnection(new URL("https://worker.example/turn-credentials"));
        TurnWorkerHttpRequest.configure(connection, "test-firebase-id-token");

        check("POST".equals(connection.getRequestMethod()), "method is POST");
        check(!connection.getDoOutput(), "request body output is disabled");
        check(!connection.getInstanceFollowRedirects(), "redirects are rejected");
        check("Bearer test-firebase-id-token".equals(connection.getRequestProperty("Authorization")),
                "current Firebase ID token is sent as bearer authorization");
        check(connection.getRequestProperty("Content-Type") == null,
                "no Content-Type is sent for an empty request");
        check(connection.getRequestProperty("Content-Length") == null,
                "no request body length is sent");
        check(connection.getConnectTimeout() == 8_000 && connection.getReadTimeout() == 12_000,
                "network timeouts remain bounded");

        boolean missingTokenRejected = false;
        try {
            TurnWorkerHttpRequest.configure(
                    new FakeConnection(new URL("https://worker.example/turn-credentials")), "  ");
        } catch (SecurityException expected) {
            missingTokenRejected = true;
        }
        check(missingTokenRejected, "missing Firebase token fails before network access");
        System.out.println("TurnWorkerHttpRequestTest: 8/8 checks passed");
    }

    private static final class FakeConnection extends HttpURLConnection {
        FakeConnection(URL url) { super(url); }
        @Override public void disconnect() { }
        @Override public boolean usingProxy() { return false; }
        @Override public void connect() { }
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
