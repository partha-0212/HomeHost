package com.homehost.redmipad;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.CookieManager;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.webkit.JavaScriptReplyProxy;
import androidx.webkit.WebMessageCompat;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Restricted renderer for an already verified and privately activated Nerds Only bundle.
 * No JavaScript interface is exported: only the exact-origin, main-frame WebMessageListener
 * named HomeHostPlugin is attached.
 */
public final class NerdsOnlyPluginActivity extends Activity {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private static final String PATH_PREFIX = "/plugins/nerds-only/";
    private static final String ENTRY_PATH = PATH_PREFIX + "index.html";
    private static final String ENTRY_URL = ORIGIN + ENTRY_PATH;
    private static final String JS_OBJECT_NAME = "HomeHostPlugin";
    private static final String CSP =
            "default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; "
            + "connect-src 'none'; frame-src 'none'; object-src 'none'; base-uri 'none'; "
            + "form-action 'none'; worker-src 'none'; media-src 'none'; manifest-src 'none'";

    private PluginBundleStore store;
    private NerdsOnlyHostApi hostApi;
    private WebView webView;
    private WebViewAssetLoader assetLoader;
    private File activeDirectory;
    private boolean pageLoaded;
    private boolean failing;
    private boolean listenerAttached;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            store = new PluginBundleStore(getFilesDir());
            activeDirectory = store.activeBundleDirectory();
            if (activeDirectory == null) {
                showUnavailableAndFinish("No verified Nerds Only plugin is installed.");
                return;
            }
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                showUnavailableAndFinish("This Android System WebView does not support the required secure host bridge.");
                return;
            }
            // Validate the private on-disk bundle and build an exact manifest file allow-list
            // before enabling JavaScript or creating a WebView.
            PluginAssetPathHandler handler = new PluginAssetPathHandler(activeDirectory);
            assetLoader = new WebViewAssetLoader.Builder()
                    .setDomain("appassets.androidplatform.net")
                    .addPathHandler(PATH_PREFIX, handler)
                    .build();
            hostApi = new NerdsOnlyHostApi(new PluginSafetyKeyVerifier(this));
            createRestrictedWebView();
        } catch (IOException | JSONException | RuntimeException invalidBundle) {
            showUnavailableAndFinish("HomeHost could not validate the installed plugin. It was not opened.");
        }
    }

    private void createRestrictedWebView() {
        WebView.setWebContentsDebuggingEnabled(false);
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(false);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.TRANSPARENT);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(false);
        settings.setDatabaseEnabled(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setBlockNetworkLoads(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);

        WebViewCompat.addWebMessageListener(
                webView, JS_OBJECT_NAME, Collections.singleton(ORIGIN),
                (view, message, sourceOrigin, isMainFrame, replyProxy) ->
                        onPluginMessage(message, sourceOrigin, isMainFrame, replyProxy));
        listenerAttached = true;

        webView.setWebViewClient(new RestrictedWebViewClient());
        webView.setWebChromeClient(new RestrictedWebChromeClient());
        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) -> {
            // Plugin downloads are never handed to another app or filesystem location.
        });

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        // The listener is registered before this first load so the bundle can communicate
        // as soon as its own same-origin JavaScript starts.
        webView.loadUrl(ENTRY_URL);
    }

    private void onPluginMessage(WebMessageCompat message, Uri sourceOrigin,
                                 boolean isMainFrame, JavaScriptReplyProxy replyProxy) {
        if (message == null || sourceOrigin == null || replyProxy == null
                || !isMainFrame || !ORIGIN.equals(sourceOrigin.toString())) {
            return;
        }
        String response = hostApi.dispatch(message.getData());
        try {
            // WebMessageListener replies are strings; plugin JS parses event.data.
            replyProxy.postMessage(response);
        } catch (RuntimeException ignored) {
            // A detached frame or destroyed WebView receives no response.
        }
    }

    private final class RestrictedWebViewClient extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(
                WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if (!isTrustedAssetUrl(uri)) return blockedResponse();
            WebResourceResponse local = assetLoader.shouldInterceptRequest(uri);
            return local == null ? blockedResponse() : local;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            // The app is a single-page bundle. No other top-level path or origin is navigable.
            return !isTrustedEntryNavigation(uri);
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return !isTrustedEntryNavigation(Uri.parse(url));
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            if (ENTRY_URL.equals(stripFragment(url)) && !pageLoaded && !failing) {
                // Confirm both the bundle root and the injected host object exist before
                // releasing the last-known-good rollback version.
                view.evaluateJavascript(
                        "(function(){return !!document.getElementById('app') && "
                        + "!!window.HomeHostPlugin && "
                        + "typeof window.HomeHostPlugin.postMessage === 'function';})()",
                        result -> {
                            if (!"true".equals(result) || failing || isFinishing()) {
                                failAndRollback();
                                return;
                            }
                            pageLoaded = true;
                            try {
                                store.markActiveHealthy();
                            } catch (IOException ignored) {
                                // Keep rollback data. A pointer cleanup failure does not expose more access.
                            }
                        });
            }
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request,
                                    WebResourceError error) {
            super.onReceivedError(view, request, error);
            if (request != null && request.isForMainFrame() && !pageLoaded) {
                failAndRollback();
            }
        }

        @Override
        public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail detail) {
            failAndRollback();
            return true;
        }
    }

    private final class RestrictedWebChromeClient extends WebChromeClient {
        @Override
        public boolean onCreateWindow(WebView view, boolean isDialog,
                                      boolean isUserGesture, android.os.Message resultMsg) {
            return false;
        }

        @Override
        public void onPermissionRequest(PermissionRequest request) {
            request.deny();
        }

        @Override
        public void onGeolocationPermissionsShowPrompt(
                String origin, android.webkit.GeolocationPermissions.Callback callback) {
            callback.invoke(origin, false, false);
        }

        @Override
        public boolean onShowFileChooser(WebView view,
                android.webkit.ValueCallback<Uri[]> filePathCallback,
                FileChooserParams fileChooserParams) {
            filePathCallback.onReceiveValue(null);
            return true;
        }

        @Override
        public boolean onJsAlert(WebView view, String url, String message,
                                 android.webkit.JsResult result) {
            result.cancel();
            return true;
        }

        @Override
        public boolean onJsConfirm(WebView view, String url, String message,
                                   android.webkit.JsResult result) {
            result.cancel();
            return true;
        }

        @Override
        public boolean onJsPrompt(WebView view, String url, String message,
                                  String defaultValue, android.webkit.JsPromptResult result) {
            result.cancel();
            return true;
        }
    }

    private boolean isTrustedAssetUrl(Uri uri) {
        return uri != null
                && "https".equalsIgnoreCase(uri.getScheme())
                && "appassets.androidplatform.net".equalsIgnoreCase(uri.getHost())
                && (uri.getPort() == -1 || uri.getPort() == 443)
                && uri.getUserInfo() == null
                && uri.getQuery() == null
                && uri.getPath() != null
                && uri.getPath().startsWith(PATH_PREFIX);
    }

    private boolean isTrustedEntryNavigation(Uri uri) {
        return isTrustedAssetUrl(uri)
                && ENTRY_PATH.equals(uri.getPath())
                && (uri.getFragment() == null || uri.getFragment().length() <= 512);
    }

    private static String stripFragment(String url) {
        int fragment = url == null ? -1 : url.indexOf('#');
        return fragment < 0 ? url : url.substring(0, fragment);
    }

    private static WebResourceResponse blockedResponse() {
        Map<String, String> headers = new HashMap<>();
        headers.put("Cache-Control", "no-store");
        headers.put("X-Content-Type-Options", "nosniff");
        return new WebResourceResponse("text/plain", "UTF-8", 403, "Blocked",
                headers, new java.io.ByteArrayInputStream(new byte[0]));
    }

    private void failAndRollback() {
        if (failing) return;
        failing = true;
        if (hostApi != null) hostApi.lock();
        // Only roll back before the plugin has passed its first-page/bridge handshake.
        // A later renderer crash must not silently uninstall an already accepted bundle.
        if (!pageLoaded) {
            try {
                if (store != null) store.rollback();
            } catch (IOException ignored) { }
        }
        if (webView != null) {
            webView.stopLoading();
            webView.loadUrl("about:blank");
        }
        finish();
    }

    private void showUnavailableAndFinish(String message) {
        new AlertDialog.Builder(this)
                .setTitle("Nerds Only unavailable")
                .setMessage(message)
                .setPositiveButton("CLOSE", (dialog, which) -> finish())
                .setOnCancelListener(dialog -> finish())
                .show();
    }

    private void destroyWebView() {
        if (hostApi != null) hostApi.lock();
        if (webView == null) return;
        try {
            if (listenerAttached && WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                WebViewCompat.removeWebMessageListener(webView, JS_OBJECT_NAME);
            }
        } catch (RuntimeException ignored) { }
        webView.stopLoading();
        webView.loadUrl("about:blank");
        webView.clearHistory();
        webView.removeAllViews();
        webView.destroy();
        webView = null;
    }

    @Override
    protected void onStop() {
        // Leaving the host Activity locks the private session immediately.
        if (hostApi != null) hostApi.lock();
        if (!isChangingConfigurations() && !isFinishing()) finish();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        destroyWebView();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (hostApi != null) hostApi.lock();
        finish();
    }

    /**
     * A manifest-derived allow-list and content-hash check prevents the WebView
     * from serving files which were not part of the verified bundle inventory.
     */
    private static final class PluginAssetPathHandler implements WebViewAssetLoader.PathHandler {
        private static final int MAX_MANIFEST_BYTES = 256 * 1024;
        private static final long MAX_FILE_BYTES = 5L * 1024L * 1024L;
        private static final long MAX_TOTAL_BYTES = 20L * 1024L * 1024L;
        private final File root;
        private final Set<String> allowedPaths = new HashSet<>();

        PluginAssetPathHandler(File root) throws IOException, JSONException {
            this.root = root.getCanonicalFile();
            loadAndVerifyInventory();
        }

        @Override
        public WebResourceResponse handle(String path) {
            try {
                if (!isSafePath(path) || !allowedPaths.contains(path)) return null;
                File file = resolve(path);
                if (!file.isFile() || file.length() > MAX_FILE_BYTES) return null;
                String mime = mimeType(path);
                Map<String, String> headers = new HashMap<>();
                headers.put("Cache-Control", "no-store");
                headers.put("X-Content-Type-Options", "nosniff");
                headers.put("Content-Security-Policy", CSP);
                return new WebResourceResponse(mime, "UTF-8", 200, "OK",
                        headers, new FileInputStream(file));
            } catch (IOException | RuntimeException error) {
                return null;
            }
        }

        private void loadAndVerifyInventory() throws IOException, JSONException {
            File manifest = resolve("manifest.json");
            if (!manifest.isFile() || manifest.length() <= 0L
                    || manifest.length() > MAX_MANIFEST_BYTES) {
                throw new IOException("Private plugin manifest is missing or oversized.");
            }
            byte[] bytes = readBounded(manifest, (int) MAX_MANIFEST_BYTES);
            JSONObject json = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
            JSONArray files = json.optJSONArray("files");
            if (files == null || files.length() == 0 || files.length() > 128) {
                throw new IOException("Private plugin inventory is invalid.");
            }
            long total = 0L;
            for (int i = 0; i < files.length(); i++) {
                JSONObject record = files.optJSONObject(i);
                if (record == null) throw new IOException("Private plugin file record is invalid.");
                String path = record.optString("path", "");
                long expectedSize = record.optLong("sizeBytes", -1L);
                String expectedHash = record.optString("sha256", "");
                if (!isSafePath(path) || allowedPaths.contains(path)
                        || expectedSize < 0L || expectedSize > MAX_FILE_BYTES
                        || !isSha256(expectedHash)) {
                    throw new IOException("Private plugin inventory contains an unsafe file.");
                }
                File payload = resolve(path);
                if (!payload.isFile() || payload.length() != expectedSize) {
                    throw new IOException("A private plugin file is missing or changed size.");
                }
                total += expectedSize;
                if (total > MAX_TOTAL_BYTES || !expectedHash.equals(sha256(payload))) {
                    throw new IOException("A private plugin file failed its stored integrity check.");
                }
                allowedPaths.add(path);
            }
            if (!allowedPaths.contains("index.html")) {
                throw new IOException("The private plugin entry point is not listed.");
            }
        }

        private File resolve(String relative) throws IOException {
            if (!isSafePath(relative)) throw new IOException("Unsafe private plugin path.");
            File file = new File(root, relative).getCanonicalFile();
            String prefix = root.getCanonicalPath() + File.separator;
            if (!file.getPath().startsWith(prefix)) {
                throw new IOException("Private plugin path escapes its bundle directory.");
            }
            return file;
        }

        private static byte[] readBounded(File file, int maximum) throws IOException {
            try (InputStream input = new FileInputStream(file);
                 java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int total = 0;
                int read;
                while ((read = input.read(buffer)) != -1) {
                    total += read;
                    if (total > maximum) throw new IOException("Private plugin file is oversized.");
                    output.write(buffer, 0, read);
                }
                return output.toByteArray();
            }
        }

        private static String sha256(File file) throws IOException {
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream input = new FileInputStream(file)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
                }
                byte[] hash = digest.digest();
                StringBuilder out = new StringBuilder(64);
                for (byte value : hash) out.append(String.format(Locale.ROOT, "%02x", value & 0xff));
                return out.toString();
            } catch (NoSuchAlgorithmException error) {
                throw new IOException("SHA-256 is unavailable.", error);
            }
        }

        private static boolean isSha256(String value) {
            if (value == null || value.length() != 64) return false;
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) return false;
            }
            return true;
        }

        private static boolean isSafePath(String path) {
            if (path == null || path.isEmpty() || path.startsWith("/")
                    || path.indexOf('\\') >= 0 || path.indexOf((char) 0) >= 0
                    || path.indexOf(':') >= 0 || path.endsWith("/")) return false;
            String[] parts = path.split("/", -1);
            for (String part : parts) {
                if (part.isEmpty() || ".".equals(part) || "..".equals(part)) return false;
            }
            return true;
        }

        private static String mimeType(String path) {
            String lower = path.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".html")) return "text/html";
            if (lower.endsWith(".css")) return "text/css";
            if (lower.endsWith(".js")) return "application/javascript";
            if (lower.endsWith(".svg")) return "image/svg+xml";
            if (lower.endsWith(".png")) return "image/png";
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
            if (lower.endsWith(".webp")) return "image/webp";
            if (lower.endsWith(".woff2")) return "font/woff2";
            String guessed = URLConnection.guessContentTypeFromName(path);
            return guessed == null ? "application/octet-stream" : guessed;
        }
    }
}
