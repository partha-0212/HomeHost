package com.homehost.redmipad;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

public class LittleWorldPetStorageTest {
    @Rule public final TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void readsWritesAndRemovesOnlyPetStateRecords() throws Exception {
        LittleWorldPetStorage storage =
                new LittleWorldPetStorage(temporary.newFolder("no-backup"));

        assertNull(storage.getItem("pet-state"));
        storage.setItem("pet-state", "{\"schemaVersion\":1}");
        storage.setItem("pet-state-recovery", "{\"recovery\":true}");

        assertEquals("{\"schemaVersion\":1}", storage.getItem("pet-state"));
        assertEquals("{\"recovery\":true}", storage.getItem("pet-state-recovery"));

        storage.removeItem("pet-state");
        assertNull(storage.getItem("pet-state"));
        assertEquals("{\"recovery\":true}", storage.getItem("pet-state-recovery"));
    }

    @Test
    public void rejectsAnyKeyOutsideTheTwoPetStateRecords() throws Exception {
        LittleWorldPetStorage storage =
                new LittleWorldPetStorage(temporary.newFolder("no-backup-keys"));
        try {
            storage.getItem("../../secrets");
            fail("Expected arbitrary keys to be rejected.");
        } catch (IllegalArgumentException expected) {
            // Expected: there is no arbitrary file or preference accessor.
        }
    }

    @Test
    public void oversizedWriteDoesNotReplaceLastKnownGoodPetState() throws Exception {
        LittleWorldPetStorage storage =
                new LittleWorldPetStorage(temporary.newFolder("no-backup-size"));
        storage.setItem("pet-state", "{\"schemaVersion\":1}");

        String oversized = new String(new char[LittleWorldPetStorage.MAX_VALUE_BYTES + 1])
                .replace('\0', 'x');
        try {
            storage.setItem("pet-state", oversized);
            fail("Expected an oversized state record to be rejected.");
        } catch (java.io.IOException expected) {
            assertEquals("{\"schemaVersion\":1}", storage.getItem("pet-state"));
        }
    }

    @Test
    public void stateSurvivesStoreRecreation() throws Exception {
        File noBackup = temporary.newFolder("no-backup-reopen");
        LittleWorldPetStorage first = new LittleWorldPetStorage(noBackup);
        first.setItem("pet-state", "{\"pets\":{\"mochi\":{\"hunger\":80}}}");

        LittleWorldPetStorage reopened = new LittleWorldPetStorage(noBackup);
        assertEquals("{\"pets\":{\"mochi\":{\"hunger\":80}}}", reopened.getItem("pet-state"));
    }
}
