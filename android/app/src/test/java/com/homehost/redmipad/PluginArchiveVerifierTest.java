package com.homehost.redmipad;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class PluginArchiveVerifierTest {
    @Rule public final TemporaryFolder temporary = new TemporaryFolder();

    private static final String HTML =
            "<!doctype html><html><head>"
            + "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'self'; "
            + "script-src 'self'; style-src 'self'; connect-src 'none'; frame-src 'none'; "
            + "object-src 'none'; base-uri 'none'; form-action 'none'\">"
            + "</head><body>Nerds Only</body></html>";

    @Test
    public void productionImportFailsClosedUntilReleaseKeyIsPinned() throws Exception {
        assertNull(PluginArchiveVerifier.productionTrustAnchor());
        assertFalse(PluginArchiveVerifier.isProductionTrustConfigured());

        KeyPair pair = newKeyPair();
        File archive = signedArchive(pair, false, false, false);
        expectRejection(archive, null,
                PluginArchiveVerifier.Rejection.RELEASE_KEY_NOT_CONFIGURED);
    }

    @Test
    public void validSignedBundlePassesWithInjectedTestTrustAnchor() throws Exception {
        KeyPair pair = newKeyPair();
        File archive = signedArchive(pair, false, false, false);
        PluginArchiveVerifier.TrustAnchor trust =
                new PluginArchiveVerifier.TrustAnchor("unit-test-key", pair.getPublic());

        PluginArchiveVerifier.VerifiedPlugin verified =
                new PluginArchiveVerifier(3).verify(archive, trust);

        assertEquals("1.0.0-test", verified.getPluginVersion());
        assertEquals(3, verified.getMinimumHostVersionCode());
        assertEquals("index.html", verified.getEntryPoint());
        assertTrue(verified.getPayloadFiles().containsKey("index.html"));
        assertTrue(verified.getPayloadFiles().containsKey("styles/app.css"));
    }

    @Test
    public void tamperedPayloadFailsItsManifestSha256Check() throws Exception {
        KeyPair pair = newKeyPair();
        File archive = signedArchive(pair, true, false, false);
        PluginArchiveVerifier.TrustAnchor trust =
                new PluginArchiveVerifier.TrustAnchor("unit-test-key", pair.getPublic());

        expectRejection(archive, trust, PluginArchiveVerifier.Rejection.INVALID_HASH);
    }

    @Test
    public void invalidEd25519SignatureIsRejected() throws Exception {
        KeyPair pair = newKeyPair();
        File archive = signedArchive(pair, false, true, false);
        PluginArchiveVerifier.TrustAnchor trust =
                new PluginArchiveVerifier.TrustAnchor("unit-test-key", pair.getPublic());

        expectRejection(archive, trust, PluginArchiveVerifier.Rejection.BAD_SIGNATURE);
    }

    @Test
    public void unsafeZipPathIsRejectedBeforeExtraction() throws Exception {
        KeyPair pair = newKeyPair();
        File archive = signedArchive(pair, false, false, true);
        PluginArchiveVerifier.TrustAnchor trust =
                new PluginArchiveVerifier.TrustAnchor("unit-test-key", pair.getPublic());

        expectRejection(archive, trust, PluginArchiveVerifier.Rejection.UNSAFE_PATH);
    }

    @Test
    public void storeActivatesNewVersionAndCanRestoreLastKnownGoodBundle() throws Exception {
        KeyPair pair = newKeyPair();
        PluginArchiveVerifier.TrustAnchor trust =
                new PluginArchiveVerifier.TrustAnchor("unit-test-key", pair.getPublic());
        PluginArchiveVerifier verifier = new PluginArchiveVerifier(3);
        PluginBundleStore store = new PluginBundleStore(temporary.newFolder("private-homehost"));

        PluginArchiveVerifier.VerifiedPlugin first = verifier.verify(
                signedArchive(pair, false, false, false, "1.0.0-one"), trust);
        PluginBundleStore.InstallResult firstInstall = store.installVerified(first);
        assertEquals(firstInstall.getDirectory(), store.activeBundleDirectory());
        assertTrue(new File(firstInstall.getDirectory(), "index.html").isFile());
        store.markActiveHealthy();

        PluginArchiveVerifier.VerifiedPlugin second = verifier.verify(
                signedArchive(pair, false, false, false, "1.0.0-two"), trust);
        PluginBundleStore.InstallResult secondInstall = store.installVerified(second);
        assertEquals(secondInstall.getDirectory(), store.activeBundleDirectory());
        assertFalse(firstInstall.getVersionId().equals(secondInstall.getVersionId()));

        // A second update is imported before the first update has passed its page handshake.
        PluginArchiveVerifier.VerifiedPlugin third = verifier.verify(
                signedArchive(pair, false, false, false, "1.0.0-three"), trust);
        PluginBundleStore.InstallResult thirdInstall = store.installVerified(third);
        assertEquals(thirdInstall.getDirectory(), store.activeBundleDirectory());
        assertFalse(firstInstall.getVersionId().equals(thirdInstall.getVersionId()));

        assertTrue(store.rollback());
        assertEquals(firstInstall.getDirectory(), store.activeBundleDirectory());
        assertFalse(store.rollback());
    }

    @Test
    public void storeDeactivatesFailedFirstInstallWhenNoRollbackVersionExists() throws Exception {
        KeyPair pair = newKeyPair();
        PluginArchiveVerifier.TrustAnchor trust =
                new PluginArchiveVerifier.TrustAnchor("unit-test-key", pair.getPublic());
        PluginArchiveVerifier.VerifiedPlugin first = new PluginArchiveVerifier(3).verify(
                signedArchive(pair, false, false, false, "1.0.0-first"), trust);
        PluginBundleStore store = new PluginBundleStore(temporary.newFolder("private-first-install"));
        store.installVerified(first);
        assertTrue(store.hasActiveBundle());
        assertTrue(store.rollback());
        assertFalse(store.hasActiveBundle());
        assertFalse(store.rollback());
    }

    private KeyPair newKeyPair() throws Exception {
        return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    }

    private File signedArchive(KeyPair pair, boolean tamperPayload,
                               boolean corruptSignature, boolean addUnsafePath) throws Exception {
        return signedArchive(pair, tamperPayload, corruptSignature, addUnsafePath, "1.0.0-test");
    }

    private File signedArchive(KeyPair pair, boolean tamperPayload,
                               boolean corruptSignature, boolean addUnsafePath,
                               String pluginVersion) throws Exception {
        byte[] html = HTML.getBytes(StandardCharsets.UTF_8);
        byte[] css = "body{font-family:sans-serif}".getBytes(StandardCharsets.UTF_8);
        byte[] actualCss = tamperPayload
                ? "body{font-family:sans-serix}".getBytes(StandardCharsets.UTF_8) : css;

        Map<String, byte[]> payload = new LinkedHashMap<>();
        payload.put("index.html", html);
        payload.put("styles/app.css", actualCss);

        String expectedCssSha = sha256(css);
        String manifest = manifest(html, expectedCssSha, pluginVersion);
        byte[] manifestBytes = manifest.getBytes(StandardCharsets.UTF_8);

        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(pair.getPrivate());
        signer.update(manifestBytes);
        byte[] signature = signer.sign();
        if (corruptSignature) signature[0] ^= 0x01;

        String signatureJson = "{\"algorithm\":\"Ed25519\","
                + "\"keyId\":\"unit-test-key\","
                + "\"signatureBase64\":\"" + Base64.getEncoder().encodeToString(signature)
                + "\"}\n";

        File file = temporary.newFile("nerds-only-" + pluginVersion + ".hhplugin");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
            put(zip, "manifest.json", manifestBytes);
            put(zip, "index.html", html);
            put(zip, "styles/app.css", actualCss);
            if (addUnsafePath) {
                put(zip, "../outside.txt", "blocked".getBytes(StandardCharsets.UTF_8));
            }
            put(zip, "META-INF/signature.json",
                    signatureJson.getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }

    private String manifest(byte[] html, String cssSha, String pluginVersion) throws Exception {
        String htmlSha = sha256(html);
        return "{"
                + "\"audience\":\"developers-and-beta-testers\","
                + "\"distribution\":\"signed_release\","
                + "\"entryPoint\":\"index.html\","
                + "\"files\":["
                + "{\"path\":\"index.html\",\"sha256\":\"" + htmlSha
                + "\",\"sizeBytes\":" + html.length + "},"
                + "{\"path\":\"styles/app.css\",\"sha256\":\"" + cssSha
                + "\",\"sizeBytes\":28}],"
                + "\"format\":\"homehost.plugin\","
                + "\"formatVersion\":1,"
                + "\"hostApiVersion\":1,"
                + "\"minimumHostVersionCode\":3,"
                + "\"nativeCode\":false,"
                + "\"pluginId\":\"nerds-only\","
                + "\"pluginVersion\":\"" + pluginVersion + "\","
                + "\"requestedCapabilities\":[\"device.status.read\",\"notes.read\"],"
                + "\"requiresSafetyKey\":true,"
                + "\"signatureAlgorithm\":\"Ed25519\","
                + "\"signingKeyId\":\"unit-test-key\","
                + "\"themes\":[\"jarvis\",\"mochi\"],"
                + "\"workspaces\":[\"CORE\",\"NODES\",\"DATA\",\"NOTES\",\"COMMS\",\"SYSTEMS\"]"
                + "}\n";
    }

    private void put(ZipOutputStream zip, String name, byte[] bytes) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(bytes);
        zip.closeEntry();
    }

    private String sha256(byte[] value) throws Exception {
        byte[] hash = java.security.MessageDigest.getInstance("SHA-256").digest(value);
        StringBuilder result = new StringBuilder(64);
        for (byte item : hash) result.append(String.format("%02x", item & 0xff));
        return result.toString();
    }

    private void expectRejection(File archive, PluginArchiveVerifier.TrustAnchor trust,
                                 PluginArchiveVerifier.Rejection expected) throws Exception {
        try {
            new PluginArchiveVerifier(3).verify(archive, trust);
            fail("Expected plugin verification to reject " + expected);
        } catch (PluginArchiveVerifier.VerificationException rejected) {
            assertEquals(expected, rejected.getRejection());
        }
    }
}
