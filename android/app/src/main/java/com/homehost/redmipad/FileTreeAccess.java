package com.homehost.redmipad;

import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.webkit.MimeTypeMap;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Owner-approved broad file access rooted at the tablet's shared internal storage.
 * Android still protects app-private Android/data and Android/obb locations.
 */
public final class FileTreeAccess {
    private final File root;
    private final String rootPath;

    public static boolean hasAccess(Context context) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager();
    }

    public FileTreeAccess(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            throw new SecurityException("Allow HomeHost to manage all files in Android Settings before starting hosting.");
        }
        try {
            File storage = Environment.getExternalStorageDirectory();
            this.root = storage.getCanonicalFile();
            this.rootPath = root.getCanonicalPath();
        } catch (IOException ex) {
            // A checked IOException cannot escape WebRtcHost's constructor. Convert
            // this storage-initialisation failure into a clear runtime failure.
            throw new IllegalStateException("Could not resolve shared internal storage.", ex);
        }
        if (!root.isDirectory() || !root.canRead()) {
            throw new IllegalStateException("Shared internal storage is not available.");
        }
    }

    public JSONObject list(String relativePath) throws Exception {
        File directory = resolve(relativePath);
        if (!directory.isDirectory()) throw new IllegalArgumentException("That item is not a folder.");
        File[] children = directory.listFiles();
        if (children == null) throw new IllegalStateException("Android could not list this folder.");
        List<File> sorted = new ArrayList<>(Arrays.asList(children));
        sorted.sort(Comparator.comparing((File f) -> !f.isDirectory())
                .thenComparing(File::getName, String.CASE_INSENSITIVE_ORDER));

        JSONArray items = new JSONArray();
        for (File child : sorted) {
            String name = child.getName();
            // Android intentionally prevents ordinary apps, including all-files apps,
            // from browsing other apps' private data and expansion files.
            if ("Android".equalsIgnoreCase(directory.getName()) &&
                    ("data".equalsIgnoreCase(name) || "obb".equalsIgnoreCase(name))) continue;
            JSONObject item = new JSONObject();
            item.put("name", name);
            item.put("path", join(relativePath, name));
            item.put("directory", child.isDirectory());
            item.put("size", child.isFile() ? Math.max(0L, child.length()) : 0L);
            item.put("modified", Math.max(0L, child.lastModified()));
            item.put("mimeType", child.isFile() ? mimeTypeFor(child.getName()) : "inode/directory");
            items.put(item);
        }
        JSONObject result = new JSONObject();
        result.put("type", "listResult");
        result.put("path", relativePath == null ? "" : relativePath);
        result.put("items", items);
        return result;
    }

    public File resolve(String relativePath) {
        String value = relativePath == null ? "" : relativePath;
        if (value.startsWith("/") || value.startsWith("\\") || value.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Invalid file path.");
        }
        if (!value.isEmpty()) {
            String[] parts = value.split("[/\\\\]", -1);
            for (String part : parts) {
                if (part.isEmpty() || ".".equals(part) || "..".equals(part)) {
                    throw new IllegalArgumentException("Invalid file path.");
                }
            }
            if (isProtectedAndroidPath(parts)) {
                throw new SecurityException("Android protects app-private Android/data and Android/obb folders.");
            }
        }
        try {
            File candidate = value.isEmpty() ? root : new File(root, value).getCanonicalFile();
            String path = candidate.getCanonicalPath();
            if (!path.equals(rootPath) && !path.startsWith(rootPath + File.separator)) {
                throw new SecurityException("That path is outside shared internal storage.");
            }
            return candidate;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Could not resolve that storage path.", ex);
        }
    }

    public File createUpload(String relativeDirectory, String fileName, String mimeType) throws IOException {
        File directory = resolve(relativeDirectory);
        if (!directory.isDirectory() || !directory.canWrite()) {
            throw new IllegalArgumentException("The selected destination folder is not writable.");
        }
        String safe = safeUploadName(fileName);
        String candidateName = safe;
        int index = 1;
        File candidate = new File(directory, candidateName);
        while (candidate.exists()) {
            int dot = safe.lastIndexOf('.');
            String base = dot > 0 ? safe.substring(0, dot) : safe;
            String ext = dot > 0 ? safe.substring(dot) : "";
            candidateName = base + " (" + index++ + ")" + ext;
            candidate = new File(directory, candidateName);
            if (index > 1000) throw new IllegalStateException("Too many files with the same name.");
        }
        File canonical = candidate.getCanonicalFile();
        String path = canonical.getCanonicalPath();
        if (!path.startsWith(rootPath + File.separator)) {
            throw new SecurityException("The upload destination is outside shared internal storage.");
        }
        if (!canonical.createNewFile()) throw new IOException("Android could not create the destination file.");
        return canonical;
    }

    public static String mimeTypeFor(String fileName) {
        if (fileName != null) {
            int dot = fileName.lastIndexOf('.');
            if (dot >= 0 && dot < fileName.length() - 1) {
                String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                        fileName.substring(dot + 1).toLowerCase(java.util.Locale.ROOT));
                if (mime != null) return mime;
            }
        }
        return "application/octet-stream";
    }

    private static boolean isProtectedAndroidPath(String[] parts) {
        return parts.length >= 2 && "Android".equalsIgnoreCase(parts[0]) &&
                ("data".equalsIgnoreCase(parts[1]) || "obb".equalsIgnoreCase(parts[1]));
    }

    private static String safeUploadName(String name) {
        String n = name == null ? "upload.bin" : name.replace('/', '_').replace('\\', '_').trim();
        if (n.isEmpty() || ".".equals(n) || "..".equals(n)) return "upload.bin";
        return n.length() > 180 ? n.substring(n.length() - 180) : n;
    }

    private static String join(String parent, String child) {
        if (parent == null || parent.isEmpty()) return child;
        return parent + "/" + child;
    }
}
