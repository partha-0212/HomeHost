package com.mochihub.remote;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Encrypted durable local outbox/inbox for chat messages and note revisions.
 *
 * Production storage must be app-private internal storage and use an Android Keystore
 * AES-256-GCM key. Message payloads are also carried only over an authenticated WebRTC
 * DataChannel (DTLS); this class provides durable storage/idempotency, not transport trust.
 *
 * No unsent outbox item is automatically evicted to make room. Capacity exhaustion fails
 * closed and must be surfaced to the user rather than silently losing a message.
 */
public final class DurableCommunicationStore {
    private static final byte[] MAGIC = new byte[] { 'M', 'H', 'C', 'M', 'S', '1' };
    private static final int VERSION = 1;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int MAX_FILE_BYTES = 16 * 1024 * 1024;
    private static final int MAX_RECORDS = 5_000;
    private static final int MAX_BODY_BYTES = 64 * 1024;
    private static final int MAX_ATTACHMENTS = 16;
    private static final int MAX_PEERS_PER_ACK_SET = 100;
    private static final String FILE_NAME = "mochi-communications-v1.enc";

    private final File file;
    private final String ownerUid;
    private final String localDeviceId;
    private final SecretKey encryptionKey;
    private final byte[] associatedData;
    private final SecureRandom random = new SecureRandom();
    private final LinkedHashMap<String, MessageRecord> messages = new LinkedHashMap<>();
    private final LinkedHashMap<String, NoteRevision> noteRevisions = new LinkedHashMap<>();
    private final LinkedHashMap<String, String> noteHeads = new LinkedHashMap<>();

    public DurableCommunicationStore(File appPrivateDirectory, String ownerUid,
                                     String localDeviceId, SecretKey encryptionKey) throws Exception {
        if (appPrivateDirectory == null || encryptionKey == null) {
            throw new IllegalArgumentException("Private directory and encryption key are required.");
        }
        this.ownerUid = required(ownerUid, 128, "owner UID");
        this.localDeviceId = deviceId(localDeviceId);
        this.encryptionKey = encryptionKey;
        File directory = appPrivateDirectory.getCanonicalFile();
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("Could not create private communications directory.");
        if (!directory.isDirectory() || !directory.canRead() || !directory.canWrite()) {
            throw new SecurityException("Communications directory is not app-private and writable.");
        }
        this.file = new File(directory, FILE_NAME).getCanonicalFile();
        if (!directory.getCanonicalPath().equals(file.getParent())) {
            throw new SecurityException("Communications store path escaped app-private directory.");
        }
        this.associatedData = ("MochiHub:DurableCommunicationStore:v1:" + this.ownerUid + ":" + this.localDeviceId)
                .getBytes(StandardCharsets.UTF_8);
        load();
    }

    /** Creates and durably stores an outgoing message before the caller sends it over WebRTC. */
    public synchronized MessageRecord enqueueMessage(String peerDeviceId, String body,
            List<String> attachmentTransferIds, long createdAtMillis) throws Exception {
        String peer = deviceId(peerDeviceId);
        if (peer.equals(localDeviceId)) throw new IllegalArgumentException("Cannot message this device itself.");
        validateBody(body, attachmentTransferIds == null || attachmentTransferIds.isEmpty());
        if (createdAtMillis <= 0L) throw new IllegalArgumentException("Message timestamp is invalid.");
        List<String> attachments = validateAttachments(attachmentTransferIds);

        ensureCapacity(messages.size() + 1, "messages");
        String id = randomId();
        MessageRecord record = new MessageRecord(id, localDeviceId, peer, createdAtMillis,
                body == null ? "" : body, attachments, Collections.<String>emptySet());
        messages.put(id, record);
        persistOrRollback(() -> messages.remove(id));
        return record;
    }

    /**
     * Stores an incoming message after the caller authenticates the active peer/session.
     * Replaying the same message ID and digest is idempotent; a different payload under an
     * existing ID is rejected.
     */
    public synchronized ReceiveResult receiveMessage(MessageRecord incoming,
            String authenticatedPeerDeviceId) throws Exception {
        if (incoming == null) throw new IllegalArgumentException("Incoming message is required.");
        String peer = deviceId(authenticatedPeerDeviceId);
        if (!incoming.senderDeviceId.equals(peer) || !incoming.recipientDeviceId.equals(localDeviceId)) {
            throw new SecurityException("Incoming message is not addressed to this authenticated device.");
        }
        validateBody(incoming.body, incoming.attachmentTransferIds.isEmpty());
        MessageRecord existing = messages.get(incoming.messageId);
        if (existing != null) {
            if (!existing.contentDigest().equals(incoming.contentDigest())
                    || !existing.senderDeviceId.equals(incoming.senderDeviceId)
                    || !existing.recipientDeviceId.equals(incoming.recipientDeviceId)) {
                throw new SecurityException("Message ID was replayed with different content.");
            }
            return new ReceiveResult(true, existing.contentDigest());
        }
        ensureCapacity(messages.size() + 1, "messages");
        MessageRecord stored = new MessageRecord(incoming.messageId, incoming.senderDeviceId,
                incoming.recipientDeviceId, incoming.createdAtMillis, incoming.body,
                incoming.attachmentTransferIds, Collections.<String>emptySet());
        messages.put(stored.messageId, stored);
        persistOrRollback(() -> messages.remove(stored.messageId));
        return new ReceiveResult(false, stored.contentDigest());
    }

    /** Marks an outgoing message delivered only after the authenticated peer ACK matches its digest. */
    public synchronized void acknowledgeMessage(String messageId, String peerDeviceId,
            String acknowledgedDigest) throws Exception {
        MessageRecord current = messages.get(required(messageId, 64, "message ID"));
        String peer = deviceId(peerDeviceId);
        if (current == null || !current.senderDeviceId.equals(localDeviceId)
                || !current.recipientDeviceId.equals(peer)) {
            throw new SecurityException("ACK does not identify an outgoing message for this peer.");
        }
        if (!current.contentDigest().equals(acknowledgedDigest)) {
            throw new SecurityException("Message ACK digest does not match the outbox record.");
        }
        if (current.acknowledgedBy.contains(peer)) return;
        Set<String> acks = new HashSet<>(current.acknowledgedBy);
        acks.add(peer);
        messages.put(current.messageId, current.withAcks(acks));
        persistOrRollback(() -> messages.put(current.messageId, current));
    }

    public synchronized List<MessageRecord> pendingMessagesForPeer(String peerDeviceId, int limit) {
        String peer = deviceId(peerDeviceId);
        int bounded = clampLimit(limit);
        ArrayList<MessageRecord> result = new ArrayList<>();
        for (MessageRecord message : messages.values()) {
            if (message.senderDeviceId.equals(localDeviceId)
                    && message.recipientDeviceId.equals(peer)
                    && !message.acknowledgedBy.contains(peer)) {
                result.add(message);
            }
        }
        result.sort(Comparator.comparingLong(item -> item.createdAtMillis));
        if (result.size() > bounded) result = new ArrayList<>(result.subList(0, bounded));
        return Collections.unmodifiableList(result);
    }

    public synchronized List<MessageRecord> messageHistory(String peerDeviceId, int limit) {
        String peer = deviceId(peerDeviceId);
        int bounded = clampLimit(limit);
        ArrayList<MessageRecord> result = new ArrayList<>();
        for (MessageRecord message : messages.values()) {
            if ((message.senderDeviceId.equals(localDeviceId) && message.recipientDeviceId.equals(peer))
                    || (message.senderDeviceId.equals(peer) && message.recipientDeviceId.equals(localDeviceId))) {
                result.add(message);
            }
        }
        result.sort((a, b) -> Long.compare(b.createdAtMillis, a.createdAtMillis));
        if (result.size() > bounded) result = new ArrayList<>(result.subList(0, bounded));
        return Collections.unmodifiableList(result);
    }

    /**
     * Explicitly prunes delivered chat messages older than a chosen time. Pending outbox
     * messages and all note revisions are preserved.
     */
    public synchronized int pruneDeliveredMessages(long beforeMillis) throws Exception {
        if (beforeMillis <= 0L) throw new IllegalArgumentException("Prune timestamp is invalid.");
        ArrayList<String> remove = new ArrayList<>();
        for (MessageRecord message : messages.values()) {
            if (message.senderDeviceId.equals(localDeviceId)
                    && message.createdAtMillis < beforeMillis
                    && message.acknowledgedBy.contains(message.recipientDeviceId)) {
                remove.add(message.messageId);
            }
        }
        if (remove.isEmpty()) return 0;
        LinkedHashMap<String, MessageRecord> old = new LinkedHashMap<>();
        for (String id : remove) old.put(id, messages.remove(id));
        persistOrRollback(() -> messages.putAll(old));
        return remove.size();
    }

    /** Creates the first note revision and places it in the local outbox. */
    public synchronized NoteRevision createNote(String peerDeviceId, String noteId,
            String body, long updatedAtMillis) throws Exception {
        String peer = deviceId(peerDeviceId);
        if (peer.equals(localDeviceId)) throw new IllegalArgumentException("Cannot share a note with this device itself.");
        String id = noteId == null || noteId.isEmpty() ? randomId() : identifier(noteId, "note ID");
        if (hasNote(id)) throw new IllegalStateException("Note ID already exists.");
        validateBody(body, false);
        if (updatedAtMillis <= 0L) throw new IllegalArgumentException("Note timestamp is invalid.");
        ensureCapacity(noteRevisions.size() + 1, "note revisions");
        NoteRevision revision = new NoteRevision(id, randomId(), "", localDeviceId,
                peer, updatedAtMillis, body, false, false, Collections.<String>emptySet());
        noteRevisions.put(revision.revisionId, revision);
        noteHeads.put(id, revision.revisionId);
        persistOrRollback(() -> {
            noteRevisions.remove(revision.revisionId);
            noteHeads.remove(id);
        });
        return revision;
    }

    /** Creates a new linear note revision only if the caller's expected head is still current. */
    public synchronized NoteRevision reviseNote(String peerDeviceId, String noteId,
            String expectedHeadRevisionId, String body, boolean tombstone,
            long updatedAtMillis) throws Exception {
        String peer = deviceId(peerDeviceId);
        String id = identifier(noteId, "note ID");
        String currentHead = noteHeads.get(id);
        if (currentHead == null || !currentHead.equals(expectedHeadRevisionId)) {
            throw new IllegalStateException("Note changed on this device; refresh and resolve the current revision first.");
        }
        NoteRevision parent = noteRevisions.get(currentHead);
        if (parent == null || !parent.authorDeviceId.equals(localDeviceId)
                || !parent.peerDeviceId.equals(peer)) {
            throw new SecurityException("Note head is not owned by this local peer relationship.");
        }
        validateBody(body, tombstone);
        if (updatedAtMillis <= 0L) throw new IllegalArgumentException("Note timestamp is invalid.");
        ensureCapacity(noteRevisions.size() + 1, "note revisions");
        NoteRevision revision = new NoteRevision(id, randomId(), currentHead, localDeviceId,
                peer, updatedAtMillis, body, tombstone, false, Collections.<String>emptySet());
        noteRevisions.put(revision.revisionId, revision);
        noteHeads.put(id, revision.revisionId);
        persistOrRollback(() -> {
            noteRevisions.remove(revision.revisionId);
            noteHeads.put(id, currentHead);
        });
        return revision;
    }

    /**
     * Accepts a peer note revision. A revision whose parent is not the current head is
     * preserved as a conflict branch; it never overwrites the local head.
     */
    public synchronized NoteReceiveResult receiveNoteRevision(NoteRevision incoming,
            String authenticatedPeerDeviceId) throws Exception {
        if (incoming == null) throw new IllegalArgumentException("Incoming note revision is required.");
        String peer = deviceId(authenticatedPeerDeviceId);
        if (!incoming.authorDeviceId.equals(peer) || !incoming.peerDeviceId.equals(localDeviceId)) {
            throw new SecurityException("Note revision is not addressed to this authenticated peer.");
        }
        validateBody(incoming.body, incoming.tombstone);
        NoteRevision existing = noteRevisions.get(incoming.revisionId);
        if (existing != null) {
            if (!existing.contentDigest().equals(incoming.contentDigest())) {
                throw new SecurityException("Note revision ID was replayed with different content.");
            }
            return new NoteReceiveResult(true, existing.conflict, existing.contentDigest());
        }
        ensureCapacity(noteRevisions.size() + 1, "note revisions");
        String head = noteHeads.get(incoming.noteId);
        boolean conflict = !((head == null && incoming.parentRevisionId.isEmpty())
                || (head != null && head.equals(incoming.parentRevisionId)));
        NoteRevision stored = incoming.withConflict(conflict);
        noteRevisions.put(stored.revisionId, stored);
        if (!conflict) noteHeads.put(stored.noteId, stored.revisionId);
        persistOrRollback(() -> {
            noteRevisions.remove(stored.revisionId);
            if (!conflict) {
                if (head == null) noteHeads.remove(stored.noteId);
                else noteHeads.put(stored.noteId, head);
            }
        });
        return new NoteReceiveResult(false, conflict, stored.contentDigest());
    }

    /** Acknowledges an outgoing note revision only after peer storage commits it. */
    public synchronized void acknowledgeNoteRevision(String revisionId, String peerDeviceId,
            String acknowledgedDigest) throws Exception {
        String id = identifier(revisionId, "revision ID");
        String peer = deviceId(peerDeviceId);
        NoteRevision current = noteRevisions.get(id);
        if (current == null || !current.authorDeviceId.equals(localDeviceId)
                || !current.peerDeviceId.equals(peer)) {
            throw new SecurityException("Note ACK does not identify an outgoing revision for this peer.");
        }
        if (!current.contentDigest().equals(acknowledgedDigest)) {
            throw new SecurityException("Note ACK digest does not match the revision.");
        }
        if (current.acknowledgedBy.contains(peer)) return;
        Set<String> acks = new HashSet<>(current.acknowledgedBy);
        acks.add(peer);
        noteRevisions.put(id, current.withAcks(acks));
        persistOrRollback(() -> noteRevisions.put(id, current));
    }

    /**
     * Resolves a conflict by creating a new revision whose parent is the chosen branch.
     * Both prior branches remain in the revision history.
     */
    public synchronized NoteRevision resolveNoteConflict(String peerDeviceId, String noteId,
            String chosenRevisionId, String newBody, boolean tombstone,
            long updatedAtMillis) throws Exception {
        String peer = deviceId(peerDeviceId);
        String id = identifier(noteId, "note ID");
        NoteRevision chosen = noteRevisions.get(identifier(chosenRevisionId, "revision ID"));
        if (chosen == null || !chosen.noteId.equals(id)
                || !(chosen.authorDeviceId.equals(localDeviceId) || chosen.authorDeviceId.equals(peer))) {
            throw new SecurityException("Chosen note revision is not part of this peer relationship.");
        }
        validateBody(newBody, tombstone);
        if (updatedAtMillis <= 0L) throw new IllegalArgumentException("Note timestamp is invalid.");
        ensureCapacity(noteRevisions.size() + 1, "note revisions");
        String previousHead = noteHeads.get(id);
        NoteRevision revision = new NoteRevision(id, randomId(), chosen.revisionId,
                localDeviceId, peer, updatedAtMillis, newBody, tombstone, false,
                Collections.<String>emptySet());
        noteRevisions.put(revision.revisionId, revision);
        noteHeads.put(id, revision.revisionId);
        persistOrRollback(() -> {
            noteRevisions.remove(revision.revisionId);
            if (previousHead == null) noteHeads.remove(id);
            else noteHeads.put(id, previousHead);
        });
        return revision;
    }

    /** All not-yet-acknowledged local revisions, in parent-before-child order. */
    public synchronized List<NoteRevision> pendingNoteRevisionsForPeer(String peerDeviceId, int limit) {
        String peer = deviceId(peerDeviceId);
        int bounded = clampLimit(limit);
        ArrayList<NoteRevision> result = new ArrayList<>();
        for (NoteRevision revision : noteRevisions.values()) {
            if (revision.authorDeviceId.equals(localDeviceId)
                    && revision.peerDeviceId.equals(peer)
                    && !revision.acknowledgedBy.contains(peer)) result.add(revision);
        }
        result.sort(Comparator.comparingLong(item -> item.updatedAtMillis));
        if (result.size() > bounded) result = new ArrayList<>(result.subList(0, bounded));
        return Collections.unmodifiableList(result);
    }

    public synchronized List<NoteSnapshot> notesForPeer(String peerDeviceId) {
        String peer = deviceId(peerDeviceId);
        ArrayList<NoteSnapshot> result = new ArrayList<>();
        for (Map.Entry<String, String> entry : noteHeads.entrySet()) {
            NoteRevision head = noteRevisions.get(entry.getValue());
            if (head == null || !head.peerDeviceId.equals(peer)
                    || head.tombstone) continue;
            int conflicts = 0;
            for (NoteRevision revision : noteRevisions.values()) {
                if (revision.noteId.equals(head.noteId) && revision.conflict) conflicts++;
            }
            result.add(new NoteSnapshot(head, conflicts));
        }
        result.sort(Comparator.comparingLong(item -> item.head.updatedAtMillis));
        return Collections.unmodifiableList(result);
    }

    public synchronized int messageCount() { return messages.size(); }
    public synchronized int noteRevisionCount() { return noteRevisions.size(); }

    private boolean hasNote(String noteId) {
        for (NoteRevision revision : noteRevisions.values()) if (revision.noteId.equals(noteId)) return true;
        return false;
    }

    private void ensureCapacity(int size, String label) {
        if (size > MAX_RECORDS) throw new IllegalStateException("Durable " + label + " limit reached; no pending data was discarded.");
    }

    private void persistOrRollback(Runnable rollback) throws Exception {
        try {
            persist();
        } catch (Exception error) {
            rollback.run();
            throw error;
        }
    }

    private void load() throws Exception {
        if (!file.exists()) return;
        if (file.length() < MAGIC.length + IV_BYTES + 16 || file.length() > MAX_FILE_BYTES) {
            throw new SecurityException("Encrypted communications store length is invalid.");
        }
        byte[] encoded = readBounded(file);
        if (!MessageDigest.isEqual(MAGIC, java.util.Arrays.copyOf(encoded, MAGIC.length))) {
            throw new SecurityException("Encrypted communications store header is invalid.");
        }
        byte[] iv = java.util.Arrays.copyOfRange(encoded, MAGIC.length, MAGIC.length + IV_BYTES);
        byte[] encrypted = java.util.Arrays.copyOfRange(encoded, MAGIC.length + IV_BYTES, encoded.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, encryptionKey, new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(associatedData);
        byte[] plain = cipher.doFinal(encrypted);
        if (plain.length > MAX_FILE_BYTES) throw new SecurityException("Communications plaintext is oversized.");
        decodeState(plain);
    }

    private void persist() throws Exception {
        byte[] plain = encodeState();
        if (plain.length > MAX_FILE_BYTES - MAGIC.length - IV_BYTES - 64) {
            throw new IllegalStateException("Encrypted communications store is full.");
        }
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, encryptionKey, new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(associatedData);
        byte[] encrypted = cipher.doFinal(plain);
        ByteBuffer buffer = ByteBuffer.allocate(MAGIC.length + IV_BYTES + encrypted.length);
        buffer.put(MAGIC).put(iv).put(encrypted);
        File temporary = new File(file.getParentFile(), file.getName() + ".tmp");
        try (FileOutputStream output = new FileOutputStream(temporary, false)) {
            output.write(buffer.array());
            output.getFD().sync();
        }
        try {
            Files.move(temporary.toPath(), file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException unsupported) {
            temporary.delete();
            throw new IOException("Atomic communications-store update is unavailable.", unsupported);
        }
    }

    private byte[] encodeState() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(VERSION);
        out.writeInt(messages.size());
        for (MessageRecord message : messages.values()) {
            writeString(out, message.messageId);
            writeString(out, message.senderDeviceId);
            writeString(out, message.recipientDeviceId);
            out.writeLong(message.createdAtMillis);
            writeString(out, message.body);
            out.writeInt(message.attachmentTransferIds.size());
            for (String id : message.attachmentTransferIds) writeString(out, id);
            writeStringSet(out, message.acknowledgedBy);
        }
        out.writeInt(noteRevisions.size());
        for (NoteRevision revision : noteRevisions.values()) {
            writeString(out, revision.noteId);
            writeString(out, revision.revisionId);
            writeString(out, revision.parentRevisionId);
            writeString(out, revision.authorDeviceId);
            writeString(out, revision.peerDeviceId);
            out.writeLong(revision.updatedAtMillis);
            writeString(out, revision.body);
            out.writeBoolean(revision.tombstone);
            out.writeBoolean(revision.conflict);
            writeStringSet(out, revision.acknowledgedBy);
        }
        out.writeInt(noteHeads.size());
        for (Map.Entry<String, String> head : noteHeads.entrySet()) {
            writeString(out, head.getKey());
            writeString(out, head.getValue());
        }
        out.flush();
        return bytes.toByteArray();
    }

    private void decodeState(byte[] plain) throws Exception {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(plain));
        if (in.readInt() != VERSION) throw new SecurityException("Unsupported communications-store version.");
        int messageCount = checkedCount(in.readInt());
        for (int i = 0; i < messageCount; i++) {
            String id = readString(in, 64);
            String sender = deviceId(readString(in, 64));
            String recipient = deviceId(readString(in, 64));
            long createdAt = in.readLong();
            String body = readString(in, MAX_BODY_BYTES);
            int attachmentCount = in.readInt();
            if (attachmentCount < 0 || attachmentCount > MAX_ATTACHMENTS) throw new SecurityException("Attachment count is invalid.");
            ArrayList<String> attachments = new ArrayList<>();
            for (int j = 0; j < attachmentCount; j++) attachments.add(identifier(readString(in, 64), "attachment transfer ID"));
            Set<String> acks = readStringSet(in);
            MessageRecord record = new MessageRecord(id, sender, recipient, createdAt, body, attachments, acks);
            if (messages.put(id, record) != null) throw new SecurityException("Duplicate message ID in encrypted store.");
        }
        int noteCount = checkedCount(in.readInt());
        for (int i = 0; i < noteCount; i++) {
            String noteId = identifier(readString(in, 64), "note ID");
            String revisionId = identifier(readString(in, 64), "revision ID");
            String parentId = readString(in, 64);
            String author = deviceId(readString(in, 64));
            String peer = deviceId(readString(in, 64));
            long updatedAt = in.readLong();
            String body = readString(in, MAX_BODY_BYTES);
            boolean tombstone = in.readBoolean();
            boolean conflict = in.readBoolean();
            Set<String> acks = readStringSet(in);
            NoteRevision revision = new NoteRevision(noteId, revisionId, parentId, author,
                    peer, updatedAt, body, tombstone, conflict, acks);
            if (noteRevisions.put(revisionId, revision) != null) throw new SecurityException("Duplicate note revision ID in encrypted store.");
        }
        int headCount = checkedCount(in.readInt());
        for (int i = 0; i < headCount; i++) {
            String noteId = identifier(readString(in, 64), "note ID");
            String revisionId = identifier(readString(in, 64), "note revision ID");
            NoteRevision revision = noteRevisions.get(revisionId);
            if (revision == null || !revision.noteId.equals(noteId)) throw new SecurityException("Note head references an invalid revision.");
            noteHeads.put(noteId, revisionId);
        }
        if (in.available() != 0) throw new SecurityException("Trailing communications-store data.");
        ensureCapacity(messages.size(), "messages");
        ensureCapacity(noteRevisions.size(), "note revisions");
    }

    private static byte[] readBounded(File file) throws IOException {
        try (FileInputStream input = new FileInputStream(file); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > MAX_FILE_BYTES) throw new SecurityException("Communications store exceeds size limit.");
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    private static int checkedCount(int value) {
        if (value < 0 || value > MAX_RECORDS) throw new SecurityException("Communications record count is invalid.");
        return value;
    }

    private static void writeString(DataOutputStream out, String value) throws IOException {
        byte[] data = value.getBytes(StandardCharsets.UTF_8);
        if (data.length > MAX_BODY_BYTES) throw new IllegalArgumentException("Communications string exceeds size limit.");
        out.writeInt(data.length);
        out.write(data);
    }

    private static String readString(DataInputStream in, int maxBytes) throws IOException {
        int length = in.readInt();
        if (length < 0 || length > maxBytes || length > in.available()) throw new SecurityException("Communications string length is invalid.");
        byte[] value = new byte[length];
        in.readFully(value);
        return new String(value, StandardCharsets.UTF_8);
    }

    private static void writeStringSet(DataOutputStream out, Set<String> values) throws IOException {
        if (values.size() > MAX_PEERS_PER_ACK_SET) throw new IllegalArgumentException("Too many peer ACK records.");
        out.writeInt(values.size());
        ArrayList<String> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        for (String value : sorted) writeString(out, value);
    }

    private static Set<String> readStringSet(DataInputStream in) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > MAX_PEERS_PER_ACK_SET) throw new SecurityException("Peer ACK set size is invalid.");
        HashSet<String> values = new HashSet<>();
        for (int i = 0; i < count; i++) {
            String peer = deviceId(readString(in, 64));
            if (!values.add(peer)) throw new SecurityException("Duplicate peer in ACK set.");
        }
        return values;
    }

    private static List<String> validateAttachments(List<String> values) {
        if (values == null || values.isEmpty()) return Collections.emptyList();
        if (values.size() > MAX_ATTACHMENTS) throw new IllegalArgumentException("Too many message attachments.");
        ArrayList<String> result = new ArrayList<>();
        for (String id : values) result.add(identifier(id, "attachment transfer ID"));
        return Collections.unmodifiableList(result);
    }

    private static void validateBody(String body, boolean attachmentsEmpty) {
        String value = body == null ? "" : body;
        int bytes = value.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > MAX_BODY_BYTES) throw new IllegalArgumentException("Message or note body exceeds 64 KiB.");
        if (value.trim().isEmpty() && attachmentsEmpty) throw new IllegalArgumentException("Message must contain text or an attachment.");
    }

    private static int clampLimit(int limit) {
        if (limit < 1) return 1;
        return Math.min(limit, 500);
    }

    private String randomId() {
        byte[] id = new byte[16];
        random.nextBytes(id);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(id);
    }

    private static String required(String value, int max, String label) {
        if (value == null || value.trim().isEmpty() || value.length() > max) {
            throw new IllegalArgumentException("Invalid " + label + ".");
        }
        return value.trim();
    }

    private static String deviceId(String value) {
        String id = required(value, 64, "device ID");
        if (!id.matches("[A-Za-z0-9_-]{16,64}")) throw new IllegalArgumentException("Invalid device ID.");
        return id;
    }

    private static String identifier(String value, String label) {
        String id = required(value, 64, label);
        if (!id.matches("[A-Za-z0-9_-]{16,64}")) throw new IllegalArgumentException("Invalid " + label + ".");
        return id;
    }

    public static final class MessageRecord {
        public final String messageId;
        public final String senderDeviceId;
        public final String recipientDeviceId;
        public final long createdAtMillis;
        public final String body;
        public final List<String> attachmentTransferIds;
        public final Set<String> acknowledgedBy;

        private MessageRecord(String id, String sender, String recipient, long createdAt,
                String body, List<String> attachments, Set<String> acknowledgedBy) {
            this.messageId = identifier(id, "message ID");
            this.senderDeviceId = deviceId(sender);
            this.recipientDeviceId = deviceId(recipient);
            if (this.senderDeviceId.equals(this.recipientDeviceId)) throw new IllegalArgumentException("Message sender and recipient must differ.");
            if (createdAt <= 0L) throw new IllegalArgumentException("Message timestamp is invalid.");
            this.createdAtMillis = createdAt;
            this.body = body == null ? "" : body;
            this.attachmentTransferIds = validateAttachments(attachments);
            this.acknowledgedBy = Collections.unmodifiableSet(new HashSet<>(acknowledgedBy));
            validateBody(this.body, this.attachmentTransferIds.isEmpty());
        }

        public static MessageRecord fromWire(String id, String sender, String recipient,
                long createdAtMillis, String body, List<String> attachmentTransferIds) {
            return new MessageRecord(id, sender, recipient, createdAtMillis, body,
                    attachmentTransferIds, Collections.<String>emptySet());
        }

        public String contentDigest() throws Exception {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(messageId.getBytes(StandardCharsets.UTF_8));
            digest.update(senderDeviceId.getBytes(StandardCharsets.UTF_8));
            digest.update(recipientDeviceId.getBytes(StandardCharsets.UTF_8));
            digest.update(ByteBuffer.allocate(8).putLong(createdAtMillis).array());
            digest.update(body.getBytes(StandardCharsets.UTF_8));
            for (String attachment : attachmentTransferIds) digest.update(attachment.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest.digest());
        }

        private MessageRecord withAcks(Set<String> acks) {
            return new MessageRecord(messageId, senderDeviceId, recipientDeviceId,
                    createdAtMillis, body, attachmentTransferIds, acks);
        }
    }

    public static final class NoteRevision {
        public final String noteId;
        public final String revisionId;
        public final String parentRevisionId;
        public final String authorDeviceId;
        public final String peerDeviceId;
        public final long updatedAtMillis;
        public final String body;
        public final boolean tombstone;
        public final boolean conflict;
        public final Set<String> acknowledgedBy;

        private NoteRevision(String noteId, String revisionId, String parent,
                String author, String peer, long updatedAt, String body, boolean tombstone,
                boolean conflict, Set<String> acknowledgedBy) {
            this.noteId = identifier(noteId, "note ID");
            this.revisionId = identifier(revisionId, "revision ID");
            this.parentRevisionId = parent == null ? "" : parent;
            if (!this.parentRevisionId.isEmpty()) identifier(this.parentRevisionId, "parent revision ID");
            this.authorDeviceId = deviceId(author);
            this.peerDeviceId = deviceId(peer);
            if (this.authorDeviceId.equals(this.peerDeviceId)) throw new IllegalArgumentException("Note author and peer must differ.");
            if (updatedAt <= 0L) throw new IllegalArgumentException("Note timestamp is invalid.");
            this.updatedAtMillis = updatedAt;
            this.body = body == null ? "" : body;
            this.tombstone = tombstone;
            this.conflict = conflict;
            this.acknowledgedBy = Collections.unmodifiableSet(new HashSet<>(acknowledgedBy));
            validateBody(this.body, tombstone);
        }

        public static NoteRevision fromWire(String noteId, String revisionId, String parentRevisionId,
                String author, String peer, long updatedAtMillis, String body, boolean tombstone) {
            return new NoteRevision(noteId, revisionId, parentRevisionId, author, peer,
                    updatedAtMillis, body, tombstone, false, Collections.<String>emptySet());
        }

        public String contentDigest() throws Exception {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(noteId.getBytes(StandardCharsets.UTF_8));
            digest.update(revisionId.getBytes(StandardCharsets.UTF_8));
            digest.update(parentRevisionId.getBytes(StandardCharsets.UTF_8));
            digest.update(authorDeviceId.getBytes(StandardCharsets.UTF_8));
            digest.update(peerDeviceId.getBytes(StandardCharsets.UTF_8));
            digest.update(ByteBuffer.allocate(8).putLong(updatedAtMillis).array());
            digest.update(body.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) (tombstone ? 1 : 0));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest.digest());
        }

        private NoteRevision withAcks(Set<String> acks) {
            return new NoteRevision(noteId, revisionId, parentRevisionId, authorDeviceId,
                    peerDeviceId, updatedAtMillis, body, tombstone, conflict, acks);
        }

        private NoteRevision withConflict(boolean value) {
            return new NoteRevision(noteId, revisionId, parentRevisionId, authorDeviceId,
                    peerDeviceId, updatedAtMillis, body, tombstone, value, acknowledgedBy);
        }
    }

    public static final class ReceiveResult {
        public final boolean duplicate;
        public final String contentDigest;
        private ReceiveResult(boolean duplicate, String digest) {
            this.duplicate = duplicate;
            this.contentDigest = digest;
        }
    }

    public static final class NoteReceiveResult {
        public final boolean duplicate;
        public final boolean conflict;
        public final String contentDigest;
        private NoteReceiveResult(boolean duplicate, boolean conflict, String digest) {
            this.duplicate = duplicate;
            this.conflict = conflict;
            this.contentDigest = digest;
        }
    }

    public static final class NoteSnapshot {
        public final NoteRevision head;
        public final int conflictCount;
        private NoteSnapshot(NoteRevision head, int conflicts) {
            this.head = head;
            this.conflictCount = conflicts;
        }
    }
}
