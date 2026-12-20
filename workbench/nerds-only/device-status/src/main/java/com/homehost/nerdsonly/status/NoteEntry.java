package com.homehost.nerdsonly.status;

public final class NoteEntry {
    private final String id, title, mimeType, sourceLabel;
    private final long sizeBytes, modifiedAtMillis;

    public NoteEntry(String id, String title, String mimeType, long sizeBytes,
                     long modifiedAtMillis, String sourceLabel) {
        if (sizeBytes < -1L || modifiedAtMillis < 0L) throw new IllegalArgumentException("Note metadata is invalid.");
        this.id = clean(id); this.title = clean(title); this.mimeType = clean(mimeType);
        this.sizeBytes = sizeBytes; this.modifiedAtMillis = modifiedAtMillis;
        this.sourceLabel = clean(sourceLabel);
        if (this.id.isEmpty() || this.title.isEmpty()) throw new IllegalArgumentException("A note requires a stable ID and title.");
    }
    public String getId(){return id;} public String getTitle(){return title;}
    public String getMimeType(){return mimeType;} public long getSizeBytes(){return sizeBytes;}
    public long getModifiedAtMillis(){return modifiedAtMillis;} public String getSourceLabel(){return sourceLabel;}
    private static String clean(String v){return v==null?"":v.trim();}
}
