package com.mochihub.remote;

import java.net.HttpURLConnection;
import java.net.URL;

/** Pure-Java regression for the native Worker's bodyless POST request contract. */
public final class TurnWorkerHttpRequestTest {
    public static void main(String[] args) throws Exception {
        URL endpoint = TurnWorkerHttpRequest.validateEndpoint("https://worker.example/turn-credentials");
        check("https".equals(endpoint.getProtocol()), "Worker endpoint is HTTPS");
        check("/turn-credentials".equals(endpoint.getPath()), "Worker endpoint path is exact");

        boolean httpRejected = false;
        try {
            TurnWorkerHttpRequest.validateEndpoint("http://worker.example/turn-credentials");
        } catch (IllegalArgumentException expected) { httpRejected = true; }
        check(httpRejected, "plain HTTP endpoint rejected");

        boolean wrongPathRejected = false;
        try {
            TurnWorkerHttpRequest.validateEndpoint("https://worker.example/other");
        } catch (IllegalArgumentException expected) { wrongPathRejected = true; }
        check(wrongPathRejected, "wrong Worker path rejected");

        boolean userInfoRejected = false;
        try {
            TurnWorkerHttpRequest.validateEndpoint("https://user@worker.example/turn-credentials");
        } catch (IllegalArgumentException expected) { userInfoRejected = true; }
        check(userInfoRejected, "URL user-info rejected");

        FakeConnection connection = new FakeConnection(new URL("https://worker.example/turn-credentials"));
        TurnWorkerHttpRequest.configure(connection, "test-firebase-id-token");

        check(TurnWorkerContract.METHOD.equals(connection.getRequestMethod()), "method is POST");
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
        System.out.println("TurnWorkerHttpRequestTest: endpoint and bodyless request contract passed");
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
