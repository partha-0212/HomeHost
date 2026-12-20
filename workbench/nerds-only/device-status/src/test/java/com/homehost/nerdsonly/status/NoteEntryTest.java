package com.homehost.nerdsonly.status;

import org.junit.Test;
import static org.junit.Assert.*;

public class NoteEntryTest {
    @Test public void noteStoresMetadataOnly() {
        NoteEntry note=new NoteEntry("hash-123","Groceries.md","text/markdown",120L,1_800_000_000_000L,"Selected Notes folder");
        assertEquals("Groceries.md",note.getTitle());
        assertEquals("text/markdown",note.getMimeType());
        assertEquals(120L,note.getSizeBytes());
        assertEquals("Selected Notes folder",note.getSourceLabel());
    }
    @Test(expected=IllegalArgumentException.class) public void noteRequiresStableId(){
        new NoteEntry("","Note.txt","text/plain",5L,1L,"source");
    }
    @Test public void unavailableIsNotEmpty(){
        NotesSnapshot s=NotesSnapshot.unavailable("No provider");
        assertFalse(s.getNotes().hasValue());
        assertEquals(DeviceStatusSnapshot.Availability.UNAVAILABLE,s.getNotes().getAvailability());
    }
}
