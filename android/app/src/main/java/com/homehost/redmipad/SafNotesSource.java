package com.homehost.redmipad;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import com.homehost.nerdsonly.status.DeviceStatusSnapshot;
import com.homehost.nerdsonly.status.NoteEntry;
import com.homehost.nerdsonly.status.NotesSnapshot;
import com.homehost.nerdsonly.status.NotesSource;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Read-only SAF-backed Notes index.
 *
 * It only visits user-selected document trees with persisted READ permission.
 * It never opens Android/data, app-private databases or encrypted note stores.
 * Note bodies are loaded only on explicit read and are never cached in Firebase.
 */
public final class SafNotesSource implements NotesSource {
    private static final String PREFS = "homehost_notes_access";
    private static final String KEY_TREES = "selected_tree_uris";
    private static final String SOURCE = "Android Storage Access Framework";
    private static final int MAX_DEPTH = 6;
    private static final int MAX_NOTES = 500;
    private static final int MAX_PREVIEW_BYTES = 256 * 1024;
    private static final int BUFFER_SIZE = 8192;
    private static final String[] CHILD_COLUMNS = {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
    };

    private final Context context;
    private final ContentResolver resolver;
    private final SharedPreferences prefs;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final CopyOnWriteArrayList<Registration> observers = new CopyOnWriteArrayList<>();
    private final Object indexLock = new Object();
    private final Map<String, Uri> noteUris = new HashMap<>();
    private final Map<String, NoteEntry> noteEntries = new HashMap<>();
    private volatile NotesSnapshot current;
    private volatile boolean closed;

    public SafNotesSource(Context context) {
        this.context = context.getApplicationContext();
        this.resolver = this.context.getContentResolver();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.current = NotesSnapshot.unknown("Checking selected note folders.");
        refresh();
    }

    @Override public NotesSnapshot currentSnapshot() {
        return current;
    }

    @Override public Subscription observe(Executor executor, Observer observer) {
        if (executor == null || observer == null) {
            throw new IllegalArgumentException("An executor and observer are required.");
        }
        if (closed) throw new IllegalStateException("Notes source is closed.");
        Registration registration = new Registration(executor, observer);
        observers.add(registration);
        executor.execute(() -> {
            if (!registration.disposed && !closed) observer.onSnapshot(current);
        });
        return registration;
    }

    @Override public void addFolderGrant(String uriText, int grantFlags) {
        if (closed) throw new IllegalStateException("Notes source is closed.");
        if (uriText == null || uriText.trim().isEmpty()) throw new IllegalArgumentException("A folder URI is required.");
        Uri uri = Uri.parse(uriText);
        if (!DocumentsContract.isTreeUri(uri)) {
            throw new IllegalArgumentException("Choose a folder from Android's document picker.");
        }
        int readFlag = grantFlags & android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION;
        if (readFlag == 0) throw new SecurityException("The selected folder did not grant read access.");
        resolver.takePersistableUriPermission(uri, readFlag);
        boolean persisted = false;
        for (android.content.UriPermission permission : resolver.getPersistedUriPermissions()) {
            if (uri.equals(permission.getUri()) && permission.isReadPermission()) {
                persisted = true;
                break;
            }
        }
        if (!persisted) throw new SecurityException("Android did not retain read access to this folder.");
        Set<String> trees = readTrees();
        trees.add(uri.toString());
        prefs.edit().putStringSet(KEY_TREES, trees).apply();
        refresh();
    }

    @Override public void refresh() {
        if (closed) return;
        try {
            worker.execute(this::scan);
        } catch (RuntimeException rejected) {
            current = NotesSnapshot.unavailable("The Notes scanner is not available.");
            dispatch(current);
        }
    }

    @Override public void readNote(String noteId, Executor callbackExecutor, ReadCallback callback) {
        if (callbackExecutor == null || callback == null) {
            throw new IllegalArgumentException("A callback executor and callback are required.");
        }
        if (closed) {
            callbackExecutor.execute(() -> callback.onError("Notes source is closed."));
            return;
        }
        try {
            worker.execute(() -> {
                try {
                    Uri uri;
                    NoteEntry note;
                    synchronized (indexLock) {
                        uri = noteUris.get(noteId);
                        note = noteEntries.get(noteId);
                    }
                    if (uri == null || note == null) {
                        scan();
                        synchronized (indexLock) {
                            uri = noteUris.get(noteId);
                            note = noteEntries.get(noteId);
                        }
                    }
                    if (uri == null || note == null) throw new IllegalArgumentException("That note is no longer in an approved folder. Refresh the list.");
                    if (note.getSizeBytes() > MAX_PREVIEW_BYTES) {
                        throw new IllegalArgumentException("This note is larger than the 256 KB preview limit. It remains listed, but is not opened here.");
                    }
                    String text = readUtf8(uri);
                    NoteEntry resolved = note;
                    callbackExecutor.execute(() -> callback.onRead(resolved, text));
                } catch (Exception error) {
                    String detail = error.getMessage() == null ? "Could not read this note." : error.getMessage();
                    callbackExecutor.execute(() -> callback.onError(detail));
                }
            });
        } catch (RuntimeException rejected) {
            callbackExecutor.execute(() -> callback.onError("The Notes reader is not available."));
        }
    }

    @Override public void close() {
        closed = true;
        observers.forEach(registration -> registration.disposed = true);
        observers.clear();
        worker.shutdownNow();
        synchronized (indexLock) {
            noteUris.clear();
            noteEntries.clear();
        }
    }

    private void scan() {
        if (closed) return;
        Set<String> trees = readTrees();
        long now = System.currentTimeMillis();
        if (trees.isEmpty()) {
            NotesSnapshot emptySource = new NotesSnapshot(now,
                    DeviceStatusSnapshot.Report.unknown(
                            "No note folders have been selected. Add a folder to index accessible text notes.",
                            SOURCE),
                    DeviceStatusSnapshot.Report.current(0, now, SOURCE));
            publish(emptySource, Collections.emptyMap(), Collections.emptyMap());
            return;
        }

        List<NoteEntry> found = new ArrayList<>();
        Map<String, Uri> foundUris = new HashMap<>();
        Map<String, NoteEntry> foundEntries = new HashMap<>();
        int failedSources = 0;
        int scannedSources = 0;
        for (String treeText : trees) {
            if (closed) return;
            Uri treeUri = Uri.parse(treeText);
            if (!hasPersistedReadGrant(treeUri)) {
                failedSources++;
                continue;
            }
            scannedSources++;
            try {
                String rootId = DocumentsContract.getTreeDocumentId(treeUri);
                Uri rootDocument = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId);
                String sourceLabel = displayName(rootDocument);
                if (sourceLabel.isEmpty()) sourceLabel = "Selected Notes folder";
                walk(treeUri, rootId, sourceLabel, 0, found, foundUris, foundEntries);
            } catch (Exception error) {
                failedSources++;
                android.util.Log.w("HomeHostNotes", "A selected Notes folder could not be indexed.", error);
            }
        }

        DeviceStatusSnapshot.Report<List<NoteEntry>> report;
        List<NoteEntry> immutable = Collections.unmodifiableList(new ArrayList<>(found));
        if (scannedSources == 0) {
            report = DeviceStatusSnapshot.Report.error(
                    "None of the selected folders currently has a valid persisted read grant. Re-select the folders.",
                    SOURCE);
        } else if (failedSources > 0) {
            report = DeviceStatusSnapshot.Report.stale(immutable, now, SOURCE,
                    failedSources + " selected note source(s) could not be read. The list may be incomplete.");
        } else {
            report = DeviceStatusSnapshot.Report.current(immutable, now, SOURCE);
        }
        DeviceStatusSnapshot.Report<Integer> sourceCount =
                DeviceStatusSnapshot.Report.current(trees.size(), now, SOURCE);
        publish(new NotesSnapshot(now, report, sourceCount), foundUris, foundEntries);
    }

    private void walk(Uri treeUri, String parentDocumentId, String sourceLabel, int depth,
                      List<NoteEntry> found, Map<String, Uri> foundUris,
                      Map<String, NoteEntry> foundEntries) throws Exception {
        if (depth > MAX_DEPTH || found.size() >= MAX_NOTES || closed) return;
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId);
        try (Cursor cursor = resolver.query(childrenUri, CHILD_COLUMNS, null, null, null)) {
            if (cursor == null) throw new IllegalStateException("Android returned no folder listing.");
            int idColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID);
            int nameColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
            int mimeColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE);
            int sizeColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE);
            int modifiedColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED);
            while (cursor.moveToNext() && found.size() < MAX_NOTES && !closed) {
                String documentId = cursor.getString(idColumn);
                String name = safeCursorString(cursor, nameColumn);
                String mime = safeCursorString(cursor, mimeColumn);
                if (documentId == null || name.isEmpty()) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    walk(treeUri, documentId, sourceLabel, depth + 1, found, foundUris, foundEntries);
                } else if (isReadableTextNote(name, mime)) {
                    long size = sizeColumn >= 0 && !cursor.isNull(sizeColumn) ? cursor.getLong(sizeColumn) : -1L;
                    long modified = modifiedColumn >= 0 && !cursor.isNull(modifiedColumn)
                            ? Math.max(0L, cursor.getLong(modifiedColumn)) : 0L;
                    Uri documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId);
                    String id = stableId(documentUri.toString());
                    NoteEntry note = new NoteEntry(id, name, mime, size, modified, sourceLabel);
                    found.add(note);
                    foundUris.put(id, documentUri);
                    foundEntries.put(id, note);
                }
            }
        }
    }

    private String readUtf8(Uri uri) throws Exception {
        try (InputStream input = resolver.openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new IllegalStateException("Android could not open this note.");
            byte[] buffer = new byte[BUFFER_SIZE];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > MAX_PREVIEW_BYTES) {
                    throw new IllegalArgumentException("This note exceeds the 256 KB preview limit.");
                }
                output.write(buffer, 0, count);
            }
            byte[] bytes = output.toByteArray();
            for (byte value : bytes) {
                if (value == 0) throw new IllegalArgumentException("This item is not plain readable text.");
            }
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }

    private void publish(NotesSnapshot snapshot, Map<String, Uri> uris,
                        Map<String, NoteEntry> entries) {
        current = snapshot;
        synchronized (indexLock) {
            noteUris.clear();
            noteUris.putAll(uris);
            noteEntries.clear();
            noteEntries.putAll(entries);
        }
        dispatch(snapshot);
    }

    private void dispatch(NotesSnapshot snapshot) {
        for (Registration registration : observers) {
            if (!registration.disposed && !closed) {
                registration.executor.execute(() -> {
                    if (!registration.disposed && !closed) registration.observer.onSnapshot(snapshot);
                });
            }
        }
    }

    private Set<String> readTrees() {
        Set<String> trees = prefs.getStringSet(KEY_TREES, Collections.emptySet());
        return trees == null ? new HashSet<>() : new HashSet<>(trees);
    }

    private boolean hasPersistedReadGrant(Uri uri) {
        for (android.content.UriPermission permission : resolver.getPersistedUriPermissions()) {
            if (uri.equals(permission.getUri()) && permission.isReadPermission()) return true;
        }
        return false;
    }

    private String displayName(Uri documentUri) {
        try (Cursor cursor = resolver.query(documentUri,
                new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) return safeCursorString(cursor, 0);
        } catch (Exception ignored) { }
        return "";
    }

    private static String safeCursorString(Cursor cursor, int index) {
        if (index < 0 || cursor.isNull(index)) return "";
        String value = cursor.getString(index);
        return value == null ? "" : value.trim();
    }

    private static boolean isReadableTextNote(String name, String mime) {
        String normalizedMime = mime == null ? "" : mime.toLowerCase(java.util.Locale.ROOT);
        if (normalizedMime.equals("text/plain") || normalizedMime.equals("text/markdown")
                || normalizedMime.equals("text/x-markdown") || normalizedMime.equals("text/csv")
                || normalizedMime.equals("text/rtf") || normalizedMime.equals("application/rtf")) return true;
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        return lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".markdown")
                || lower.endsWith(".csv") || lower.endsWith(".text") || lower.endsWith(".org")
                || lower.endsWith(".todo") || lower.endsWith(".rtf");
    }

    private static String stableId(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < 12; i++) result.append(String.format(java.util.Locale.ROOT, "%02x", digest[i]));
        return result.toString();
    }

    private final class Registration implements Subscription {
        final Executor executor;
        final Observer observer;
        volatile boolean disposed;
        Registration(Executor executor, Observer observer) { this.executor = executor; this.observer = observer; }
        @Override public void close() {
            if (disposed) return;
            disposed = true;
            observers.remove(this);
        }
    }
}
