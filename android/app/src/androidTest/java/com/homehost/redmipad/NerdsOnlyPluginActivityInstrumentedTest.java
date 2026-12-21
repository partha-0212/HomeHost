package com.homehost.redmipad;

import android.app.Activity;
import android.content.Context;
import android.webkit.WebSettings;
import android.webkit.WebView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Exercises the real in-app host Activity with a test-only local bundle fixture.
 *
 * The fixture is written directly into app-private storage and bypasses release
 * signature verification only so the WebView runtime can be tested without an
 * owner production key. Archive/signature validation is covered by JVM tests.
 */
public class NerdsOnlyPluginActivityInstrumentedTest {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private static final String ENTRY_URL = ORIGIN + "/plugins/nerds-only/index.html";

    private Context targetContext;
    private File pluginRoot;
    private ActivityScenario<NerdsOnlyPluginActivity> scenario;

    @Before
    public void setUp() throws Exception {
        targetContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        pluginRoot = new File(targetContext.getFilesDir(), "nerds-only-plugin");
        deleteRecursively(pluginRoot);
        installLocalTestFixture();
    }

    @After
    public void tearDown() {
        if (scenario != null) {
            scenario.close();
            scenario = null;
        }
        deleteRecursively(pluginRoot);
    }

    @Test
    public void restrictedWebViewAndMainFrameStringBridgeWorkTogether() throws Exception {
        scenario = ActivityScenario.launch(NerdsOnlyPluginActivity.class);
        AtomicReference<WebView> viewReference = new AtomicReference<>();
        scenario.onActivity(activity -> viewReference.set(webView(activity)));
        WebView view = viewReference.get();
        assertNotNull("The production Nerds Only Activity must create its WebView.", view);

        waitForJavascript(view, "typeof window.requestHostTest === 'function'");

        WebSettings settings = view.getSettings();
        assertFalse(settings.getAllowFileAccess());
        assertFalse(settings.getAllowContentAccess());
        assertFalse(settings.getAllowFileAccessFromFileURLs());
        assertFalse(settings.getAllowUniversalAccessFromFileURLs());
        assertFalse(settings.getDomStorageEnabled());
        assertFalse(settings.getDatabaseEnabled());
        assertFalse(settings.getJavaScriptCanOpenWindowsAutomatically());
        assertFalse(settings.supportMultipleWindows());
        assertEquals(WebSettings.MIXED_CONTENT_NEVER_ALLOW, settings.getMixedContentMode());
        assertTrue(settings.getBlockNetworkLoads());

        String initialUrl = evaluate(view, "location.href");
        assertTrue("Only the fixed trusted appassets entry point may load.",
                initialUrl.contains(ENTRY_URL));

        // security.lock is safe to call before unlock and returns a serialized JSON
        // response through JavaScriptReplyProxy. The bundle receives that response
        // as a String in event.data and stores it for this assertion.
        evaluate(view, "window.requestHostTest()");
        String response = waitForValue(view,
                "document.getElementById('app').dataset.bridgeResponse || ''",
                "locked", 10_000L);
        assertTrue("The bridge reply must be JSON text, not an object: " + response,
                response.contains("requestId") && response.contains("ok") && response.contains("locked"));
        assertTrue(response.contains("true"));

        // Top-level external navigation and unlisted paths under the local origin
        // must be rejected by the production WebViewClient.
        evaluate(view,
                "(function(){var a=document.createElement('a');a.href='https://example.com/';" +
                "document.body.appendChild(a);a.click();return true;})()");
        Thread.sleep(400L);
        assertEquals(ENTRY_URL, currentUrl(view));

        evaluate(view,
                "(function(){var a=document.createElement('a');" +
                "a.href='" + ORIGIN + "/plugins/nerds-only/not-listed.html';" +
                "document.body.appendChild(a);a.click();return true;})()");
        Thread.sleep(400L);
        assertEquals(ENTRY_URL, currentUrl(view));
    }

    private void installLocalTestFixture() throws Exception {
        File versions = new File(pluginRoot, "versions");
        if (!versions.mkdirs() && !versions.isDirectory()) {
            throw new IllegalStateException("Could not create the test plugin version directory.");
        }

        String html = "<!doctype html><html><head><meta charset=\"utf-8\">" +
                "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">" +
                "<title>Host runtime fixture</title></head><body>" +
                "<main id=\"app\">fixture ready</main><script src=\"bridge.js\"></script>" +
                "</body></html>";
        String javascript =
                "(function(){'use strict';" +
                "var root=document.getElementById('app');" +
                "window.HomeHostPlugin.onmessage=function(event){" +
                "if(typeof event.data==='string')root.dataset.bridgeResponse=event.data;" +
                "else root.dataset.bridgeResponse='NON_STRING';};" +
                "window.requestHostTest=function(){" +
                "window.HomeHostPlugin.postMessage(JSON.stringify({" +
                "apiVersion:1,requestId:'instrumented-lock',method:'security.lock',payload:{}}));};" +
                "root.dataset.bridgeReady='true';})();";

        byte[] htmlBytes = html.getBytes(StandardCharsets.UTF_8);
        byte[] jsBytes = javascript.getBytes(StandardCharsets.UTF_8);
        JSONArray files = new JSONArray();
        files.put(fileRecord("bridge.js", jsBytes));
        files.put(fileRecord("index.html", htmlBytes));
        byte[] manifestBytes = new JSONObject().put("files", files)
                .toString().getBytes(StandardCharsets.UTF_8);
        String versionId = sha256(manifestBytes);

        File versionDirectory = new File(versions, versionId);
        if (!versionDirectory.mkdirs() && !versionDirectory.isDirectory()) {
            throw new IllegalStateException("Could not create the test plugin version.");
        }
        write(new File(versionDirectory, "manifest.json"), manifestBytes);
        write(new File(versionDirectory, "index.html"), htmlBytes);
        write(new File(versionDirectory, "bridge.js"), jsBytes);
        write(new File(pluginRoot, "active-version"),
                (versionId + "\n").getBytes(StandardCharsets.UTF_8));
    }

    private static JSONObject fileRecord(String path, byte[] bytes) throws Exception {
        return new JSONObject()
                .put("path", path)
                .put("sizeBytes", bytes.length)
                .put("sha256", sha256(bytes));
    }

    private static void write(File file, byte[] bytes) throws Exception {
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IllegalStateException("Could not create test fixture parent.");
        }
        try (FileOutputStream output = new FileOutputStream(file, false)) {
            output.write(bytes);
            output.flush();
            output.getFD().sync();
        }
    }

    private static WebView webView(Activity activity) {
        try {
            Field field = NerdsOnlyPluginActivity.class.getDeclaredField("webView");
            field.setAccessible(true);
            return (WebView) field.get(activity);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Could not inspect the production host WebView.", error);
        }
    }

    private static void waitForJavascript(WebView view, String expression) throws Exception {
        waitForValue(view, expression, "true", 10_000L);
    }

    private static String waitForValue(WebView view, String expression,
                                       String expectedSubstring, long timeoutMillis) throws Exception {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        String last = "";
        while (System.currentTimeMillis() < deadline) {
            last = evaluate(view, expression);
            if (last != null && last.contains(expectedSubstring)) return last;
            Thread.sleep(100L);
        }
        throw new AssertionError("Timed out waiting for WebView expression. Last value: " + last);
    }

    private static String evaluate(WebView view, String expression) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> value = new AtomicReference<>("");
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                view.evaluateJavascript(expression, result -> {
                    value.set(result == null ? "" : result);
                    latch.countDown();
                }));
        assertTrue("WebView JavaScript evaluation did not complete.",
                latch.await(5, TimeUnit.SECONDS));
        return value.get();
    }

    private static String currentUrl(WebView view) throws Exception {
        AtomicReference<String> value = new AtomicReference<>("");
        InstrumentationRegistry.getInstrumentation().runOnMainSync(
                () -> value.set(view.getUrl() == null ? "" : view.getUrl()));
        return value.get();
    }

    private static String sha256(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder result = new StringBuilder(64);
        for (byte value : digest) result.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
        return result.toString();
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        file.setWritable(true);
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursively(child);
            }
        }
        file.delete();
    }
}
