package com.homehost.nerdsonly.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Metadata-only read-only note index. Note bodies are fetched separately. */
public final class NotesSnapshot {
    private final long capturedAtMillis;
    private final DeviceStatusSnapshot.Report<List<NoteEntry>> notes;
    private final DeviceStatusSnapshot.Report<Integer> selectedSourceCount;

    public NotesSnapshot(long capturedAtMillis,
                         DeviceStatusSnapshot.Report<List<NoteEntry>> notes,
                         DeviceStatusSnapshot.Report<Integer> selectedSourceCount) {
        if (capturedAtMillis <= 0L) throw new IllegalArgumentException("Snapshot timestamp is required.");
        this.capturedAtMillis = capturedAtMillis;
        this.notes = freeze(Objects.requireNonNull(notes, "notes"));
        this.selectedSourceCount = Objects.requireNonNull(selectedSourceCount, "selectedSourceCount");
    }
    public static NotesSnapshot unavailable(String detail) {
        long now=Math.max(1L,System.currentTimeMillis());
        return new NotesSnapshot(now,
            DeviceStatusSnapshot.Report.unavailable(detail,"HomeHost Notes source"),
            DeviceStatusSnapshot.Report.unknown("Source count is unavailable.","HomeHost Notes source"));
    }
    public static NotesSnapshot unknown(String detail) {
        long now=Math.max(1L,System.currentTimeMillis());
        return new NotesSnapshot(now,
            DeviceStatusSnapshot.Report.unknown(detail,"HomeHost Notes source"),
            DeviceStatusSnapshot.Report.unknown("Source count is unverified.","HomeHost Notes source"));
    }
    public long getCapturedAtMillis(){return capturedAtMillis;}
    public DeviceStatusSnapshot.Report<List<NoteEntry>> getNotes(){return notes;}
    public DeviceStatusSnapshot.Report<Integer> getSelectedSourceCount(){return selectedSourceCount;}
    private static DeviceStatusSnapshot.Report<List<NoteEntry>> freeze(DeviceStatusSnapshot.Report<List<NoteEntry>> r){
        if(!r.hasValue()) return r;
        List<NoteEntry> copy=Collections.unmodifiableList(new ArrayList<>(r.getValue()));
        return r.isStale()?DeviceStatusSnapshot.Report.stale(copy,r.getObservedAtMillis(),r.getSource(),r.getDetail())
                :DeviceStatusSnapshot.Report.current(copy,r.getObservedAtMillis(),r.getSource());
    }
}
