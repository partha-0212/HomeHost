package com.homehost.redmipad;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * App-private, versioned storage for already-verified Nerds Only plugin bundles.
 *
 * The verifier must succeed before this class is called. Files are written to a
 * fresh staging directory, re-hashed from disk, and made read-only before an
 * atomic active-version pointer change. One previous version is retained until
 * the host reports that the new bundle opened successfully.
 */
public final class PluginBundleStore {
    private static final String MANIFEST_NAME = "manifest.json";
    private static final String ENTRY_POINT = "index.html";
    private static final int MAX_MANIFEST_BYTES = 256 * 1024;

    private final File root;
    private final File stagingRoot;
    private final File versionsRoot;
    private final File activePointer;
    private final File rollbackPointer;
    private final File healthyPointer;

    public PluginBundleStore(File appPrivateDirectory) throws IOException {
        if (appPrivateDirectory == null) {
            throw new IllegalArgumentException("An app-private directory is required.");
        }
        this.root = new File(appPrivateDirectory, "nerds-only-plugin");
        this.stagingRoot = new File(root, "staging");
        this.versionsRoot = new File(root, "versions");
        this.activePointer = new File(root, "active-version");
        this.rollbackPointer = new File(root, "rollback-version");
        this.healthyPointer = new File(root, "healthy-version");
        ensureDirectory(root);
        ensureDirectory(stagingRoot);
        ensureDirectory(versionsRoot);
        cleanupAbandonedStaging();
        cleanupInactiveVersions();
    }

    public static final class InstallResult {
        private final String versionId;
        private final String pluginVersion;
        private final File directory;

        private InstallResult(String versionId, String pluginVersion, File directory) {
            this.versionId = versionId;
            this.pluginVersion = pluginVersion;
            this.directory = directory;
        }

        public String getVersionId() { return versionId; }
        public String getPluginVersion() { return pluginVersion; }
        public File getDirectory() { return directory; }
    }

    /**
     * Installs a VerifiedPlugin produced by PluginArchiveVerifier. Callers cannot
     * construct VerifiedPlugin directly, so raw archives cannot reach this method.
     */
    public synchronized InstallResult installVerified(
            PluginArchiveVerifier.VerifiedPlugin plugin) throws IOException {
        if (plugin == null) throw new IllegalArgumentException("A verified plugin is required.");

        byte[] manifestBytes = plugin.getManifestBytes();
        if (manifestBytes.length == 0 || manifestBytes.length > MAX_MANIFEST_BYTES) {
            throw new IOException("Verified plugin manifest is outside the storage limit.");
        }
        String versionId = sha256(manifestBytes);
        if (!isVersionId(versionId)) throw new IOException("Could not identify the verified bundle.");

        Map<String, byte[]> payload = plugin.getPayloadFiles();
        if (payload.isEmpty() || !payload.containsKey(ENTRY_POINT)) {
            throw new IOException("The verified plugin has no local entry point.");
        }

        activeBundleDirectory(); // validate the current pointer and target before replacing it.
        String currentId = readPointer(activePointer);
        String lastKnownGoodId = readPointer(healthyPointer);
        File candidateDirectory = new File(versionsRoot, versionId);

        if (versionId.equals(currentId) && candidateDirectory.isDirectory()) {
            return new InstallResult(versionId, plugin.getPluginVersion(), candidateDirectory);
        }

        File stage = new File(stagingRoot, versionId + "-" + UUID.randomUUID());
        ensureDirectory(stage);
        try {
            writeNewFile(stage, MANIFEST_NAME, manifestBytes);
            if (!sameManifest(stage, manifestBytes)) {
                throw new IOException("The staged plugin manifest did not survive the private write intact.");
            }
            Map<String, JSONObject> expected = readExpectedFiles(manifestBytes);
            List<String> paths = new ArrayList<>(payload.keySet());
            Collections.sort(paths);

            for (String path : paths) {
                byte[] bytes = payload.get(path);
                JSONObject record = expected.get(path);
                if (record == null || record.optLong("sizeBytes", -1L) != bytes.length) {
                    throw new IOException("Verified manifest inventory changed before staging.");
                }
                writeNewFile(stage, path, bytes);
                File stagedFile = resolveInside(stage, path);
                if (stagedFile.length() != bytes.length
                        || !sha256(stagedFile).equals(record.optString("sha256", ""))) {
                    throw new IOException("A staged plugin file failed its second integrity check.");
                }
            }

            if (expected.size() != payload.size()) {
                throw new IOException("The staged plugin inventory is incomplete.");
            }
            File stagedEntry = resolveInside(stage, plugin.getEntryPoint());
            if (!stagedEntry.isFile()) throw new IOException("The staged entry point is missing.");

            makePayloadReadOnly(stage);
            if (candidateDirectory.exists()) {
                if (!sameManifest(candidateDirectory, manifestBytes)) {
                    throw new IOException("A different plugin already occupies this version identifier.");
                }
                deleteRecursively(stage);
            } else {
                if (!stage.renameTo(candidateDirectory)) {
                    throw new IOException("HomeHost could not atomically move the verified bundle into place.");
                }
            }

            // Preserve the last version that passed the host page/bridge handshake.
            // A previously imported but never accepted candidate must never replace it.
            if (lastKnownGoodId != null && isVersionId(lastKnownGoodId)
                    && new File(versionsRoot, lastKnownGoodId).isDirectory()) {
                writePointer(rollbackPointer, lastKnownGoodId);
            } else {
                rollbackPointer.delete();
            }
            writePointer(activePointer, versionId);
            return new InstallResult(versionId, plugin.getPluginVersion(), candidateDirectory);
        } catch (JSONException error) {
            throw new IOException("The verified plugin manifest could not be re-read for staging.", error);
        } finally {
            if (stage.exists()) deleteRecursively(stage);
            // If activation failed after the version directory was moved, leave it
            // as an inactive verified orphan. Cleanup removes it without touching
            // either the active or rollback version.
        }
    }

    /** Returns the current verified bundle directory, or null when none is active. */
    public synchronized File activeBundleDirectory() throws IOException {
        String id = readPointer(activePointer);
        if (id == null) return null;
        if (!isVersionId(id)) throw new IOException("The active plugin pointer is invalid.");
        File directory = new File(versionsRoot, id);
        if (!directory.isDirectory() || !new File(directory, MANIFEST_NAME).isFile()
                || !new File(directory, ENTRY_POINT).isFile()) {
            throw new IOException("The active plugin version is incomplete.");
        }
        return directory;
    }

    public synchronized boolean hasActiveBundle() throws IOException {
        return activeBundleDirectory() != null;
    }

    /** Retain the new version and release the one-version rollback slot after a healthy launch. */
    public synchronized void markActiveHealthy() throws IOException {
        if (activeBundleDirectory() == null) {
            throw new IOException("There is no active plugin to mark healthy.");
        }
        String active = readPointer(activePointer);
        if (active == null) throw new IOException("There is no active plugin to mark healthy.");
        writePointer(healthyPointer, active);
        rollbackPointer.delete();
        cleanupInactiveVersions();
    }

    /** Restore the last-known-good version after the new version fails startup validation. */
    public synchronized boolean rollback() throws IOException {
        String previous = readPointer(rollbackPointer);
        if (previous == null) {
            String active = readPointer(activePointer);
            String healthy = readPointer(healthyPointer);
            if (active == null || active.equals(healthy)) return false;
            if (healthy != null && new File(versionsRoot, healthy).isDirectory()) {
                writePointer(activePointer, healthy);
                cleanupInactiveVersions();
                return true;
            }
            // A failed first install has no last-known-good version to restore.
            if (!activePointer.delete() && activePointer.exists()) {
                throw new IOException("HomeHost could not deactivate the failed first plugin.");
            }
            cleanupInactiveVersions();
            return true;
        }
        if (!isVersionId(previous)) return false;
        File previousDirectory = new File(versionsRoot, previous);
        if (!previousDirectory.isDirectory()
                || !new File(previousDirectory, MANIFEST_NAME).isFile()
                || !new File(previousDirectory, ENTRY_POINT).isFile()) {
            rollbackPointer.delete();
            return false;
        }
        writePointer(activePointer, previous);
        writePointer(healthyPointer, previous);
        rollbackPointer.delete();
        cleanupInactiveVersions();
        return true;
    }

    /** Remove interrupted staging folders and inactive versions outside active/rollback. */
    public synchronized void cleanup() throws IOException {
        cleanupAbandonedStaging();
        cleanupInactiveVersions();
    }

    private void cleanupAbandonedStaging() throws IOException {
        File[] children = stagingRoot.listFiles();
        if (children == null) return;
        for (File child : children) deleteRecursively(child);
    }

    private void cleanupInactiveVersions() throws IOException {
        Set<String> keep = new HashSet<>();
        String active = readPointer(activePointer);
        String rollback = readPointer(rollbackPointer);
        String healthy = readPointer(healthyPointer);
        if (active != null && isVersionId(active)) keep.add(active);
        if (rollback != null && isVersionId(rollback)) keep.add(rollback);
        if (healthy != null && isVersionId(healthy)) keep.add(healthy);
        File[] children = versionsRoot.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isDirectory() && !keep.contains(child.getName())) {
                deleteRecursively(child);
            }
        }
    }

    private Map<String, JSONObject> readExpectedFiles(byte[] manifestBytes)
            throws JSONException, IOException {
        String json = new String(manifestBytes, StandardCharsets.UTF_8);
        JSONObject manifest = new JSONObject(json);
        JSONArray files = manifest.optJSONArray("files");
        if (files == null) throw new IOException("Verified manifest is missing file records.");
        Map<String, JSONObject> result = new HashMap<>();
        for (int i = 0; i < files.length(); i++) {
            JSONObject record = files.optJSONObject(i);
            if (record == null) throw new IOException("Verified manifest contains an invalid file record.");
            String path = record.optString("path", "");
            if (!isSafeRelativePath(path) || result.put(path, record) != null) {
                throw new IOException("Verified manifest contains duplicate or unsafe paths.");
            }
        }
        return result;
    }

    private boolean sameManifest(File directory, byte[] expected) throws IOException {
        File manifest = new File(directory, MANIFEST_NAME);
        if (!manifest.isFile() || manifest.length() != expected.length) return false;
        byte[] existing = readBounded(manifest, MAX_MANIFEST_BYTES);
        return MessageDigest.isEqual(existing, expected);
    }

    private void writeNewFile(File stage, String relativePath, byte[] bytes) throws IOException {
        File destination = resolveInside(stage, relativePath);
        File parent = destination.getParentFile();
        ensureDirectory(parent);
        if (destination.exists()) throw new IOException("A plugin path was written more than once.");
        try (FileOutputStream output = new FileOutputStream(destination, false)) {
            output.write(bytes);
            output.getFD().sync();
        }
        if (!destination.isFile() || destination.length() != bytes.length) {
            throw new IOException("A staged plugin file has an unexpected size.");
        }
    }

    private void makePayloadReadOnly(File directory) throws IOException {
        File[] children = directory.listFiles();
        if (children == null) throw new IOException("Could not inspect the staged plugin directory.");
        for (File child : children) {
            if (child.isDirectory()) {
                makePayloadReadOnly(child);
            } else if (!child.setReadOnly()) {
                throw new IOException("HomeHost could not make a verified plugin file read-only.");
            }
        }
        if (!directory.setReadOnly()) {
            throw new IOException("HomeHost could not make a verified plugin directory read-only.");
        }
    }

    private File resolveInside(File base, String relativePath) throws IOException {
        if (!isSafeRelativePath(relativePath)) {
            throw new IOException("A plugin path is unsafe for private storage.");
        }
        File destination = new File(base, relativePath);
        String basePath = base.getCanonicalPath() + File.separator;
        String destinationPath = destination.getCanonicalPath();
        if (!destinationPath.startsWith(basePath)) {
            throw new IOException("A plugin path escapes its private staging directory.");
        }
        return destination;
    }

    private void writePointer(File pointer, String versionId) throws IOException {
        if (!isVersionId(versionId)) throw new IOException("Invalid plugin version pointer.");
        File temporary = File.createTempFile(pointer.getName() + "-", ".tmp", root);
        try {
            try (FileOutputStream output = new FileOutputStream(temporary, false)) {
                output.write((versionId + "\n").getBytes(StandardCharsets.UTF_8));
                output.getFD().sync();
            }
            try {
                Files.move(temporary.toPath(), pointer.toPath(),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                throw new IOException("Private plugin storage does not support atomic pointer replacement.", unsupported);
            }
        } finally {
            if (temporary.exists()) temporary.delete();
        }
    }

    private String readPointer(File pointer) throws IOException {
        if (!pointer.isFile()) return null;
        byte[] bytes = readBounded(pointer, 128);
        String value = new String(bytes, StandardCharsets.UTF_8).trim();
        if (value.isEmpty()) return null;
        if (!isVersionId(value)) throw new IOException("A private plugin pointer is malformed.");
        return value;
    }

    private static void ensureDirectory(File directory) throws IOException {
        if (directory == null) throw new IOException("Missing private storage directory.");
        if (directory.isDirectory()) return;
        if (directory.exists() || !directory.mkdirs()) {
            throw new IOException("HomeHost could not create private plugin storage.");
        }
    }

    private static boolean isVersionId(String value) {
        if (value == null || value.length() != 64) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) return false;
        }
        return true;
    }

    private static boolean isSafeRelativePath(String path) {
        if (path == null || path.isEmpty() || path.startsWith("/")
                || path.indexOf('\\') >= 0 || path.indexOf((char) 0) >= 0
                || path.indexOf(':') >= 0 || path.endsWith("/")) return false;
        String[] parts = path.split("/", -1);
        for (String part : parts) {
            if (part.isEmpty() || ".".equals(part) || "..".equals(part)) return false;
        }
        return true;
    }

    private static String sha256(byte[] bytes) throws IOException {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder result = new StringBuilder(64);
            for (byte value : digest) result.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            return result.toString();
        } catch (NoSuchAlgorithmException error) {
            throw new IOException("SHA-256 is unavailable on this runtime.", error);
        }
    }

    private static String sha256(File file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (BufferedInputStream input = new BufferedInputStream(new FileInputStream(file))) {
                byte[] buffer = new byte[16 * 1024];
                int read;
                while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
            }
            byte[] hash = digest.digest();
            StringBuilder result = new StringBuilder(64);
            for (byte value : hash) result.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            return result.toString();
        } catch (NoSuchAlgorithmException error) {
            throw new IOException("SHA-256 is unavailable on this runtime.", error);
        }
    }

    private static byte[] readBounded(File file, int maximum) throws IOException {
        if (file.length() < 0L || file.length() > maximum) {
            throw new IOException("A private plugin file exceeds its read limit.");
        }
        try (BufferedInputStream input = new BufferedInputStream(new FileInputStream(file));
             java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > maximum) throw new IOException("A private plugin file exceeds its read limit.");
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private static void deleteRecursively(File target) throws IOException {
        if (target == null || !target.exists()) return;
        // Verified bundle trees are read-only after staging. Reopen permissions only
        // for explicit host-owned cleanup of abandoned/inactive private versions.
        target.setWritable(true);
        if (target.isDirectory()) {
            File[] children = target.listFiles();
            if (children == null) throw new IOException("Could not inspect a plugin cleanup directory.");
            for (File child : children) deleteRecursively(child);
        }
        if (!target.delete() && target.exists()) {
            throw new IOException("HomeHost could not remove an inactive plugin file.");
        }
    }
}
