package com.homehost.redmipad;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import net.i2p.crypto.eddsa.EdDSAEngine;
import net.i2p.crypto.eddsa.EdDSAPublicKey;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.security.spec.InvalidKeySpecException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Verifies a signed Nerds Only .hhplugin without extracting untrusted archive paths.
 *
 * The verifier reads the ZIP central directory (not only local ZIP headers) so it can
 * reject duplicate names, encrypted entries and Unix symlinks before payload bytes are
 * accepted. It does not install files; PluginBundleStore owns private staging/activation.
 */
public final class PluginArchiveVerifier {
    public static final int MAX_PAYLOAD_FILES = 128;
    public static final long MAX_FILE_BYTES = 5L * 1024L * 1024L;
    public static final long MAX_TOTAL_BYTES = 20L * 1024L * 1024L;
    public static final long MAX_COMPRESSED_ARCHIVE_BYTES = 21L * 1024L * 1024L;
    public static final int MAX_COMPRESSION_RATIO = 200;
    private static final int MAX_MANIFEST_BYTES = 256 * 1024;
    private static final int MAX_SIGNATURE_BYTES = 16 * 1024;
    private static final String MANIFEST_PATH = "manifest.json";
    private static final String SIGNATURE_PATH = "META-INF/signature.json";
    private static final String ENTRY_POINT = "index.html";

    private static final List<String> REQUIRED_THEMES =
            Arrays.asList("jarvis", "mochi");
    private static final List<String> REQUIRED_WORKSPACES =
            Arrays.asList("CORE", "NODES", "DATA", "NOTES", "COMMS", "SYSTEMS");
    private static final Set<String> ALLOWED_REQUESTED_CAPABILITIES =
            Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
                    "device.status.read",
                    "notes.read",
                    "storage.status.read",
                    "transfer.status.read",
                    "communications.status.read",
                    "diagnostics.read"
            )));
    private static final Set<String> FORBIDDEN_SUFFIXES =
            Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
                    ".apk", ".aar", ".dex", ".jar", ".class", ".so", ".dll",
                    ".dylib", ".exe", ".bin", ".pyc", ".pyo", ".sh", ".bat",
                    ".cmd", ".ps1"
            )));

    /**
     * Release trust is intentionally unconfigured until the owner supplies and approves
     * the Ed25519 public key. Never replace these empty values with a test/private key.
     */
    private static final String RELEASE_KEY_ID = "";
    private static final String RELEASE_PUBLIC_KEY_X509_BASE64 = "";

    public enum Rejection {
        INVALID_ARCHIVE,
        ARCHIVE_TOO_LARGE,
        TOO_MANY_ENTRIES,
        DUPLICATE_PATH,
        UNSAFE_PATH,
        NON_REGULAR_ENTRY,
        ENCRYPTED_ENTRY,
        FORBIDDEN_PAYLOAD,
        ENTRY_TOO_LARGE,
        TOTAL_TOO_LARGE,
        COMPRESSION_RATIO_TOO_HIGH,
        MISSING_MANIFEST,
        MISSING_SIGNATURE,
        MALFORMED_MANIFEST,
        NON_CANONICAL_MANIFEST,
        UNSUPPORTED_IDENTITY,
        INCOMPATIBLE_HOST,
        INVALID_FILE_INVENTORY,
        INVALID_HASH,
        INVALID_SIGNATURE_METADATA,
        UNSIGNED_PREVIEW,
        UNTRUSTED_KEY,
        RELEASE_KEY_NOT_CONFIGURED,
        BAD_SIGNATURE,
        CRYPTO_UNAVAILABLE
    }

    public static final class VerificationException extends Exception {
        private final Rejection rejection;

        VerificationException(Rejection rejection, String message) {
            super(message);
            this.rejection = rejection;
        }

        VerificationException(Rejection rejection, String message, Throwable cause) {
            super(message, cause);
            this.rejection = rejection;
        }

        public Rejection getRejection() {
            return rejection;
        }
    }

    /** Host-pinned Ed25519 release trust anchor. Test code may inject a generated key. */
    public static final class TrustAnchor {
        private final String keyId;
        private final PublicKey publicKey;

        TrustAnchor(String keyId, PublicKey publicKey) {
            this.keyId = keyId;
            this.publicKey = publicKey;
        }

        public String getKeyId() {
            return keyId;
        }
    }

    public static final class VerifiedPlugin {
        private final String pluginVersion;
        private final int minimumHostVersionCode;
        private final String entryPoint;
        private final byte[] manifestBytes;
        private final Map<String, byte[]> payloadFiles;

        private VerifiedPlugin(String pluginVersion, int minimumHostVersionCode,
                                String entryPoint, byte[] manifestBytes,
                                Map<String, byte[]> payloadFiles) {
            this.pluginVersion = pluginVersion;
            this.minimumHostVersionCode = minimumHostVersionCode;
            this.entryPoint = entryPoint;
            this.manifestBytes = manifestBytes.clone();
            Map<String, byte[]> copy = new LinkedHashMap<>();
            for (Map.Entry<String, byte[]> entry : payloadFiles.entrySet()) {
                copy.put(entry.getKey(), entry.getValue().clone());
            }
            this.payloadFiles = Collections.unmodifiableMap(copy);
        }

        public String getPluginVersion() {
            return pluginVersion;
        }

        public int getMinimumHostVersionCode() {
            return minimumHostVersionCode;
        }

        public String getEntryPoint() {
            return entryPoint;
        }

        public byte[] getManifestBytes() {
            return manifestBytes.clone();
        }

        public Map<String, byte[]> getPayloadFiles() {
            Map<String, byte[]> copy = new LinkedHashMap<>();
            for (Map.Entry<String, byte[]> entry : payloadFiles.entrySet()) {
                copy.put(entry.getKey(), entry.getValue().clone());
            }
            return Collections.unmodifiableMap(copy);
        }
    }

    private final int hostVersionCode;

    public PluginArchiveVerifier(int hostVersionCode) {
        this.hostVersionCode = hostVersionCode;
    }

    /** Returns null until the production release key has been explicitly pinned. */
    public static TrustAnchor productionTrustAnchor() {
        if (RELEASE_KEY_ID.isEmpty() || RELEASE_PUBLIC_KEY_X509_BASE64.isEmpty()) {
            return null;
        }
        try {
            byte[] encoded = Base64.getDecoder().decode(RELEASE_PUBLIC_KEY_X509_BASE64);
            PublicKey key = new EdDSAPublicKey(new X509EncodedKeySpec(encoded));
            return new TrustAnchor(RELEASE_KEY_ID, key);
        } catch (IllegalArgumentException | InvalidKeySpecException invalidKey) {
            return null;
        }
    }

    public static boolean isProductionTrustConfigured() {
        return productionTrustAnchor() != null;
    }

    public VerifiedPlugin verify(File archiveFile, TrustAnchor trust)
            throws VerificationException {
        if (archiveFile == null || !archiveFile.isFile()) {
            throw reject(Rejection.INVALID_ARCHIVE, "The selected file is not readable.");
        }
        if (archiveFile.length() <= 0L || archiveFile.length() > MAX_COMPRESSED_ARCHIVE_BYTES) {
            throw reject(Rejection.ARCHIVE_TOO_LARGE,
                    "The plugin archive is empty or exceeds the compressed size limit.");
        }

        try (ZipFile archive = new ZipFile(archiveFile)) {
            Map<String, ZipArchiveEntry> entries = inspectCentralDirectory(archive);
            ZipArchiveEntry manifestEntry = entries.get(MANIFEST_PATH);
            if (manifestEntry == null) {
                throw reject(Rejection.MISSING_MANIFEST, "The archive has no manifest.json.");
            }
            ZipArchiveEntry signatureEntry = entries.get(SIGNATURE_PATH);
            if (signatureEntry == null) {
                throw reject(Rejection.MISSING_SIGNATURE,
                        "Only signed release bundles can be installed.");
            }

            byte[] manifestBytes = readEntry(archive, manifestEntry, MAX_MANIFEST_BYTES);
            JSONObject manifest = parseCanonicalObject(manifestBytes, Rejection.MALFORMED_MANIFEST);
            validateManifestIdentity(manifest);

            if (!"signed_release".equals(manifest.optString("distribution", ""))) {
                throw reject(Rejection.UNSIGNED_PREVIEW,
                        "Unsigned development previews cannot be installed.");
            }
            if (!"Ed25519".equals(manifest.optString("signatureAlgorithm", ""))) {
                throw reject(Rejection.INVALID_SIGNATURE_METADATA,
                        "The release must declare Ed25519 signing.");
            }

            String manifestKeyId = manifest.optString("signingKeyId", "");
            if (manifestKeyId.isEmpty()) {
                throw reject(Rejection.INVALID_SIGNATURE_METADATA,
                        "The release manifest has no signing key identifier.");
            }
            if (trust == null || trust.publicKey == null || trust.keyId == null
                    || trust.keyId.isEmpty()) {
                throw reject(Rejection.RELEASE_KEY_NOT_CONFIGURED,
                        "HomeHost has no pinned Nerds Only release key yet.");
            }
            if (!trust.keyId.equals(manifestKeyId)) {
                throw reject(Rejection.UNTRUSTED_KEY,
                        "This plugin was signed by an untrusted release key.");
            }

            byte[] signatureBytes = readEntry(archive, signatureEntry, MAX_SIGNATURE_BYTES);
            JSONObject signature = parseCanonicalObject(
                    signatureBytes, Rejection.INVALID_SIGNATURE_METADATA);
            verifySignatureMetadata(signature, manifestKeyId, manifestBytes, trust);

            Map<String, byte[]> payload = readPayload(archive, entries);
            validateManifestFiles(manifest, payload);
            validateEntryPoint(manifest, payload);

            String pluginVersion = manifest.optString("pluginVersion", "");
            int minimumHost = manifest.optInt("minimumHostVersionCode", -1);
            String entryPoint = manifest.optString("entryPoint", "");
            return new VerifiedPlugin(pluginVersion, minimumHost, entryPoint,
                    manifestBytes, payload);
        } catch (VerificationException error) {
            throw error;
        } catch (IOException | RuntimeException error) {
            throw new VerificationException(Rejection.INVALID_ARCHIVE,
                    "The selected plugin archive could not be safely inspected.", error);
        }
    }

    private Map<String, ZipArchiveEntry> inspectCentralDirectory(ZipFile archive)
            throws IOException, VerificationException {
        Enumeration<ZipArchiveEntry> enumeration = archive.getEntries();
        Map<String, ZipArchiveEntry> entries = new LinkedHashMap<>();
        Set<String> foldedNames = new HashSet<>();
        long payloadTotal = 0L;
        int payloadCount = 0;
        int entryCount = 0;

        while (enumeration.hasMoreElements()) {
            ZipArchiveEntry entry = enumeration.nextElement();
            entryCount++;
            if (entryCount > MAX_PAYLOAD_FILES + 2) {
                throw reject(Rejection.TOO_MANY_ENTRIES, "The archive contains too many entries.");
            }

            String name = entry.getName();
            if (!isSafePath(name)) {
                throw reject(Rejection.UNSAFE_PATH, "The archive contains an unsafe path.");
            }
            String folded = name.toLowerCase(Locale.ROOT);
            if (!foldedNames.add(folded) || entries.containsKey(name)) {
                throw reject(Rejection.DUPLICATE_PATH,
                        "The archive contains duplicate or case-colliding paths.");
            }
            if (entry.isDirectory()) {
                throw reject(Rejection.NON_REGULAR_ENTRY,
                        "Directory entries are not permitted in a plugin archive.");
            }
            if (entry.getGeneralPurposeBit() != null
                    && entry.getGeneralPurposeBit().usesEncryption()) {
                throw reject(Rejection.ENCRYPTED_ENTRY,
                        "Encrypted ZIP entries are not permitted.");
            }
            if (entry.isUnixSymlink()) {
                throw reject(Rejection.NON_REGULAR_ENTRY,
                        "Symbolic links are not permitted in a plugin archive.");
            }
            int unixMode = entry.getUnixMode();
            if (unixMode != 0 && (unixMode & 0170000) != 0100000) {
                throw reject(Rejection.NON_REGULAR_ENTRY,
                        "Only regular files are permitted in a plugin archive.");
            }
            if (entry.getMethod() != 0 && entry.getMethod() != 8) {
                throw reject(Rejection.INVALID_ARCHIVE,
                        "The archive uses an unsupported compression method.");
            }
            if (isForbiddenPayload(name)) {
                throw reject(Rejection.FORBIDDEN_PAYLOAD,
                        "Native or executable files are not allowed in a plugin.");
            }

            long size = entry.getSize();
            long compressed = entry.getCompressedSize();
            long limit = MANIFEST_PATH.equals(name) ? MAX_MANIFEST_BYTES
                    : SIGNATURE_PATH.equals(name) ? MAX_SIGNATURE_BYTES : MAX_FILE_BYTES;
            if (size < 0L || size > limit) {
                throw reject(Rejection.ENTRY_TOO_LARGE,
                        "A plugin archive entry exceeds its permitted size.");
            }
            if (size > 0L && compressed <= 0L) {
                throw reject(Rejection.INVALID_ARCHIVE,
                        "The archive contains an invalid compressed-size value.");
            }
            if (size > 0L && compressed > 0L && size > compressed * MAX_COMPRESSION_RATIO) {
                throw reject(Rejection.COMPRESSION_RATIO_TOO_HIGH,
                        "The archive contains an entry with an unsafe compression ratio.");
            }

            if (!MANIFEST_PATH.equals(name) && !SIGNATURE_PATH.equals(name)) {
                payloadCount++;
                payloadTotal += size;
                if (payloadCount > MAX_PAYLOAD_FILES) {
                    throw reject(Rejection.TOO_MANY_ENTRIES,
                            "The plugin contains more than 128 payload files.");
                }
                if (payloadTotal > MAX_TOTAL_BYTES) {
                    throw reject(Rejection.TOTAL_TOO_LARGE,
                            "The plugin exceeds 20 MiB of expanded payload.");
                }
            }
            entries.put(name, entry);
        }
        return entries;
    }

    private Map<String, byte[]> readPayload(ZipFile archive,
                                            Map<String, ZipArchiveEntry> entries)
            throws IOException, VerificationException {
        List<String> paths = new ArrayList<>(entries.keySet());
        Collections.sort(paths);
        Map<String, byte[]> payload = new LinkedHashMap<>();
        long total = 0L;
        for (String path : paths) {
            if (MANIFEST_PATH.equals(path) || SIGNATURE_PATH.equals(path)) continue;
            byte[] bytes = readEntry(archive, entries.get(path), (int) MAX_FILE_BYTES);
            total += bytes.length;
            if (total > MAX_TOTAL_BYTES) {
                throw reject(Rejection.TOTAL_TOO_LARGE,
                        "The plugin exceeds 20 MiB of expanded payload.");
            }
            payload.put(path, bytes);
        }
        return payload;
    }

    private void validateManifestIdentity(JSONObject manifest)
            throws VerificationException {
        if (!"homehost.plugin".equals(manifest.optString("format", ""))
                || manifest.optInt("formatVersion", -1) != 1
                || !"nerds-only".equals(manifest.optString("pluginId", ""))) {
            throw reject(Rejection.UNSUPPORTED_IDENTITY,
                    "This is not a supported HomeHost Nerds Only plugin.");
        }
        if (manifest.optInt("hostApiVersion", -1) != 1
                || manifest.optInt("minimumHostVersionCode", -1) > hostVersionCode) {
            throw reject(Rejection.INCOMPATIBLE_HOST,
                    "This plugin requires a newer or incompatible HomeHost version.");
        }
        if (manifest.optInt("minimumHostVersionCode", -1) < 1
                || manifest.optString("pluginVersion", "").isEmpty()
                || !ENTRY_POINT.equals(manifest.optString("entryPoint", ""))
                || !"developers-and-beta-testers".equals(manifest.optString("audience", ""))
                || !manifest.optBoolean("requiresSafetyKey", false)
                || manifest.optBoolean("nativeCode", true)) {
            throw reject(Rejection.UNSUPPORTED_IDENTITY,
                    "The plugin manifest does not satisfy the Nerds Only host contract.");
        }
        if (!REQUIRED_THEMES.equals(readStringArray(manifest.optJSONArray("themes")))
                || !REQUIRED_WORKSPACES.equals(readStringArray(manifest.optJSONArray("workspaces")))) {
            throw reject(Rejection.UNSUPPORTED_IDENTITY,
                    "The plugin must preserve both themes and all six workspaces.");
        }
        JSONArray requested = manifest.optJSONArray("requestedCapabilities");
        if (requested == null || requested.length() == 0) {
            throw reject(Rejection.UNSUPPORTED_IDENTITY,
                    "The plugin has no declared read-only capability requests.");
        }
        for (int i = 0; i < requested.length(); i++) {
            Object value = requested.opt(i);
            if (!(value instanceof String) || !ALLOWED_REQUESTED_CAPABILITIES.contains(value)) {
                throw reject(Rejection.UNSUPPORTED_IDENTITY,
                        "The plugin requests a capability outside the approved v1 set.");
            }
        }
    }

    private void validateManifestFiles(JSONObject manifest, Map<String, byte[]> payload)
            throws VerificationException {
        JSONArray records = manifest.optJSONArray("files");
        if (records == null || records.length() != payload.size()) {
            throw reject(Rejection.INVALID_FILE_INVENTORY,
                    "The plugin file inventory does not match the archive.");
        }
        List<String> paths = new ArrayList<>(payload.keySet());
        Collections.sort(paths);
        for (int i = 0; i < paths.size(); i++) {
            JSONObject record = records.optJSONObject(i);
            if (record == null || record.length() != 3) {
                throw reject(Rejection.INVALID_FILE_INVENTORY,
                        "A plugin file inventory record is malformed.");
            }
            String path = paths.get(i);
            byte[] bytes = payload.get(path);
            if (!path.equals(record.optString("path", ""))
                    || record.optLong("sizeBytes", -1L) != bytes.length) {
                throw reject(Rejection.INVALID_FILE_INVENTORY,
                        "A plugin payload path or byte count does not match its manifest.");
            }
            String expectedHash = record.optString("sha256", "");
            String actualHash = sha256(bytes);
            if (!isLowercaseSha256(expectedHash) || !actualHash.equals(expectedHash)) {
                throw reject(Rejection.INVALID_HASH,
                        "A plugin payload failed its SHA-256 integrity check.");
            }
        }
    }

    private void validateEntryPoint(JSONObject manifest, Map<String, byte[]> payload)
            throws VerificationException {
        String path = manifest.optString("entryPoint", "");
        byte[] htmlBytes = payload.get(path);
        if (htmlBytes == null) {
            throw reject(Rejection.INVALID_FILE_INVENTORY,
                    "The plugin entry point is missing from the signed payload.");
        }
        String html;
        try {
            html = decodeUtf8(htmlBytes);
        } catch (CharacterCodingException error) {
            throw new VerificationException(Rejection.INVALID_FILE_INVENTORY,
                    "The plugin entry point is not valid UTF-8.", error);
        }
        for (String directive : Arrays.asList(
                "Content-Security-Policy",
                "script-src 'self'",
                "style-src 'self'",
                "connect-src 'none'",
                "frame-src 'none'",
                "object-src 'none'",
                "base-uri 'none'",
                "form-action 'none'")) {
            if (!html.contains(directive)) {
                throw reject(Rejection.INVALID_FILE_INVENTORY,
                        "The plugin entry point is missing a required local-content security policy.");
            }
        }
    }

    private void verifySignatureMetadata(JSONObject signature, String manifestKeyId,
                                          byte[] manifestBytes, TrustAnchor trust)
            throws VerificationException {
        if (signature.length() != 3
                || !"Ed25519".equals(signature.optString("algorithm", ""))
                || !manifestKeyId.equals(signature.optString("keyId", ""))) {
            throw reject(Rejection.INVALID_SIGNATURE_METADATA,
                    "The detached signature metadata is malformed or inconsistent.");
        }
        String encoded = signature.optString("signatureBase64", "");
        if (encoded.isEmpty()) {
            throw reject(Rejection.INVALID_SIGNATURE_METADATA,
                    "The detached signature is missing.");
        }
        final byte[] rawSignature;
        try {
            rawSignature = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException error) {
            throw new VerificationException(Rejection.INVALID_SIGNATURE_METADATA,
                    "The detached signature is not valid Base64.", error);
        }
        try {
            EdDSAPublicKey publicKey = trust.publicKey instanceof EdDSAPublicKey
                    ? (EdDSAPublicKey) trust.publicKey
                    : new EdDSAPublicKey(new X509EncodedKeySpec(trust.publicKey.getEncoded()));
            EdDSAEngine verifier = new EdDSAEngine();
            verifier.initVerify(publicKey);
            verifier.update(manifestBytes);
            if (!verifier.verify(rawSignature)) {
                throw reject(Rejection.BAD_SIGNATURE,
                        "The plugin release signature is invalid.");
            }
        } catch (VerificationException error) {
            throw error;
        } catch (GeneralSecurityException error) {
            throw new VerificationException(Rejection.CRYPTO_UNAVAILABLE,
                    "Ed25519 verification is unavailable on this Android runtime.", error);
        }
    }

    private static JSONObject parseCanonicalObject(byte[] bytes, Rejection malformed)
            throws VerificationException {
        try {
            String json = decodeUtf8(bytes);
            JSONTokener tokener = new JSONTokener(json);
            Object parsed = tokener.nextValue();
            if (!(parsed instanceof JSONObject) || tokener.nextClean() != 0) {
                throw new JSONException("Expected one JSON object with no trailing data.");
            }
            JSONObject object = (JSONObject) parsed;
            byte[] canonical = canonicalJson(object).getBytes(StandardCharsets.UTF_8);
            if (!Arrays.equals(canonical, bytes)) {
                throw reject(Rejection.NON_CANONICAL_MANIFEST,
                        "JSON must use sorted keys, compact separators and exactly one trailing LF.");
            }
            return object;
        } catch (CharacterCodingException | JSONException error) {
            throw new VerificationException(malformed,
                    "A plugin JSON document is malformed or not valid UTF-8.", error);
        }
    }

    private static String canonicalJson(Object value) throws VerificationException {
        return serializeJson(value) + "\n";
    }

    private static String serializeJson(Object value) throws VerificationException {
        if (value == null || value == JSONObject.NULL) return "null";
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            TreeMap<String, Object> sorted = new TreeMap<>();
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                sorted.put(key, object.opt(key));
            }
            StringBuilder out = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<String, Object> entry : sorted.entrySet()) {
                if (!first) out.append(',');
                first = false;
                out.append(JSONObject.quote(entry.getKey())).append(':')
                        .append(serializeJson(entry.getValue()));
            }
            return out.append('}').toString();
        }
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            StringBuilder out = new StringBuilder("[");
            for (int i = 0; i < array.length(); i++) {
                if (i > 0) out.append(',');
                out.append(serializeJson(array.opt(i)));
            }
            return out.append(']').toString();
        }
        if (value instanceof String) return JSONObject.quote((String) value);
        if (value instanceof Boolean || value instanceof Number) return value.toString();
        throw reject(Rejection.MALFORMED_MANIFEST, "The plugin JSON contains an unsupported value.");
    }

    private static List<String> readStringArray(JSONArray array) {
        if (array == null) return Collections.emptyList();
        List<String> values = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            Object item = array.opt(i);
            if (!(item instanceof String)) return Collections.emptyList();
            values.add((String) item);
        }
        return values;
    }

    private static byte[] readEntry(ZipFile archive, ZipArchiveEntry entry, int limit)
            throws IOException, VerificationException {
        try (InputStream input = archive.getInputStream(entry);
             ByteArrayOutputStream output = new ByteArrayOutputStream(
                     (int) Math.min(entry.getSize(), 64L * 1024L))) {
            byte[] buffer = new byte[16 * 1024];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > limit) {
                    throw reject(Rejection.ENTRY_TOO_LARGE,
                            "An expanded plugin entry exceeded its size limit.");
                }
                output.write(buffer, 0, read);
            }
            if (entry.getSize() != total) {
                throw reject(Rejection.INVALID_ARCHIVE,
                        "A ZIP entry's actual size did not match its central-directory size.");
            }
            return output.toByteArray();
        }
    }

    private static boolean isSafePath(String path) {
        if (path == null || path.isEmpty() || path.startsWith("/")
                || path.indexOf('\\') >= 0 || path.indexOf((char) 0) >= 0
                || path.indexOf(':') >= 0 || path.endsWith("/")) {
            return false;
        }
        String[] parts = path.split("/", -1);
        for (String part : parts) {
            if (part.isEmpty() || ".".equals(part) || "..".equals(part)) return false;
        }
        return !path.startsWith("//");
    }

    private static boolean isForbiddenPayload(String path) {
        int dot = path.lastIndexOf('.');
        return dot >= 0 && FORBIDDEN_SUFFIXES.contains(path.substring(dot).toLowerCase(Locale.ROOT));
    }

    private static boolean isLowercaseSha256(String value) {
        if (value == null || value.length() != 64) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) return false;
        }
        return true;
    }

    private static String sha256(byte[] bytes) throws VerificationException {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder out = new StringBuilder(64);
            for (byte value : digest) out.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            return out.toString();
        } catch (GeneralSecurityException error) {
            throw new VerificationException(Rejection.INVALID_HASH,
                    "SHA-256 is unavailable on this runtime.", error);
        }
    }

    private static String decodeUtf8(byte[] bytes) throws CharacterCodingException {
        return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
    }

    private static VerificationException reject(Rejection rejection, String message) {
        return new VerificationException(rejection, message);
    }
}
