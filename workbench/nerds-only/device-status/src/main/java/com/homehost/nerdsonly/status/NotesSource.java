package com.homehost.nerdsonly.status;

import java.util.concurrent.Executor;

/** Read-only note access supplied by the host app. There is deliberately no write/delete API. */
public interface NotesSource extends AutoCloseable {
    interface Observer { void onSnapshot(NotesSnapshot snapshot); }
    interface Subscription extends AutoCloseable { @Override void close(); }
    interface ReadCallback {
        void onRead(NoteEntry note, String text);
        void onError(String detail);
    }
    NotesSnapshot currentSnapshot();
    Subscription observe(Executor callbackExecutor, Observer observer);
    void addFolderGrant(String uri, int grantFlags);
    void refresh();
    void readNote(String noteId, Executor callbackExecutor, ReadCallback callback);
    @Override void close();
}
