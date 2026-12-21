package com.homehost.redmipad;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * Small app-private key/value store for the Little World pet-state adapter.
 *
 * It deliberately supports only the pet-state and corruption-recovery records.
 * Values are bounded JSON strings, stored under noBackupFilesDir so pet state
 * survives normal process/activity recreation without being included in device
 * backup. Each replacement is fsynced and atomically renamed on the same volume.
 */
final class LittleWorldPetStorage {
    static final int MAX_VALUE_BYTES = 256 * 1024;

    private final File directory;

    LittleWorldPetStorage(File noBackupFilesDirectory) throws IOException {
        if (noBackupFilesDirectory == null) {
            throw new IOException("Private no-backup storage is unavailable.");
        }
        this.directory = new File(noBackupFilesDirectory, "little-world");
        if (!directory.isDirectory() && (directory.exists() || !directory.mkdirs())) {
            throw new IOException("HomeHost could not create private Little World storage.");
        }
        cleanupPendingWrites();
    }

    synchronized String getItem(String key) throws IOException {
        File source = fileForKey(key);
        if (!source.exists()) return null;
        if (!source.isFile()) {
            throw new IOException("Little World storage record is not a regular file.");
        }
        byte[] bytes = readBounded(source);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    synchronized void setItem(String key, String value) throws IOException {
        if (value == null) throw new IllegalArgumentException("A stored value is required.");
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_VALUE_BYTES) {
            throw new IOException("Little World state exceeds the 256 KiB storage limit.");
        }

        File destination = fileForKey(key);
        File pending = new File(directory, destination.getName() + ".pending");
        if (pending.exists() && !pending.delete()) {
            throw new IOException("HomeHost could not clear an interrupted Little World write.");
        }

        try {
            try (FileOutputStream output = new FileOutputStream(pending, false)) {
                output.write(bytes);
                output.flush();
                output.getFD().sync();
            }
            try {
                Files.move(pending.toPath(), destination.toPath(),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                throw new IOException(
                        "Private Little World storage does not support atomic replacement.",
                        unsupported);
            }
        } finally {
            if (pending.exists()) pending.delete();
        }
    }

    synchronized void removeItem(String key) throws IOException {
        File target = fileForKey(key);
        if (target.exists() && !target.delete()) {
            throw new IOException("HomeHost could not remove the Little World state record.");
        }
    }

    private File fileForKey(String key) throws IOException {
        final String name;
        if ("pet-state".equals(key)) {
            name = "pet-state.json";
        } else if ("pet-state-recovery".equals(key)) {
            name = "pet-state-recovery.json";
        } else {
            throw new IllegalArgumentException("Unsupported Little World storage key.");
        }

        File candidate = new File(directory, name).getCanonicalFile();
        String expectedParent = directory.getCanonicalPath();
        if (!expectedParent.equals(candidate.getParent())) {
            throw new IOException("Little World storage path escaped its private directory.");
        }
        return candidate;
    }

    private byte[] readBounded(File source) throws IOException {
        if (source.length() < 0L || source.length() > MAX_VALUE_BYTES) {
            throw new IOException("Little World state exceeds the 256 KiB storage limit.");
        }
        try (BufferedInputStream input = new BufferedInputStream(new FileInputStream(source));
             java.io.ByteArrayOutputStream output =
                     new java.io.ByteArrayOutputStream((int) source.length())) {
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_VALUE_BYTES) {
                    throw new IOException("Little World state exceeds the 256 KiB storage limit.");
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private void cleanupPendingWrites() {
        File[] children = directory.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isFile() && child.getName().endsWith(".pending")) {
                child.delete();
            }
        }
    }
}
