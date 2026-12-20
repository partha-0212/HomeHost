package com.homehost.redmipad;

import android.content.Context;

import com.homehost.nerdsonly.status.NotesAccessRegistry;

public final class NotesAccessRuntime {
    private static SafNotesSource source;
    private NotesAccessRuntime() { }

    public static synchronized void start(Context context) {
        if (source != null) return;
        source = new SafNotesSource(context.getApplicationContext());
        NotesAccessRegistry.install(source);
    }

    public static synchronized void shutdown() {
        NotesAccessRegistry.clear();
        source = null;
    }
}
