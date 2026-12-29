package org.nanopub.extra.security;

import com.beust.jcommander.ParameterException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.nanopub.CliRunner;
import org.nanopub.NanopubProfile;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MakeKeysTest {

    @Test
    void initWithoutParams() {
        CliRunner.initJc(new MakeKeys(), new String[0]);
        // LATER we may test if keys at default location don't get overwritten
    }

    @Test
    void initInvalidParams() {
        assertThrows(ParameterException.class, () -> CliRunner.initJc(new MakeKeys(), new String[]{"AnyWrong"}));
    }

    @Test
    void initValidParams() {

        // sig alg specified
        CliRunner.initJc(new MakeKeys(), new String[]{"-a", "RSA"});

        // path specified
        final String homeFolder = System.getProperty("user.home"); // Windows compatible since Java 8
        CliRunner.initJc(new MakeKeys(), new String[]{"-f", homeFolder});

        // both specified
        CliRunner.initJc(new MakeKeys(), new String[]{"-a", "RSA", "-f", homeFolder});
    }

    @Test
    void makeRefusesDsaAndCreatesNothing(@TempDir File tempDir) {
        String prefix = new File(tempDir, "keys/id").getPath();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> MakeKeys.make(prefix, SignatureAlgorithm.DSA));

        assertEquals("Signing with DSA is no longer supported; use RSA", ex.getMessage());
        assertFalse(new File(tempDir, "keys").exists());
    }

    @Test
    void makeWithAProfileRefusesDsaAndCreatesNothing(@TempDir File tempDir) {
        File profileFile = new File(tempDir, "profile.yaml");

        assertThrows(IllegalArgumentException.class, () -> MakeKeys.make(new File(tempDir, "keys/id").getPath(),
                SignatureAlgorithm.DSA, "https://orcid.org/0000-0000-0000-0000", profileFile));

        assertFalse(new File(tempDir, "keys").exists());
        assertFalse(profileFile.exists());
    }

    @Test
    void makeCreatesKeyFiles() throws IOException {
        String path = Objects.requireNonNull(this.getClass().getResource("/")).getPath();
        String prefix = "id";
        String pathAndFileName = path + "/" + prefix;
        String algorithmName = SignatureAlgorithm.RSA.name().toLowerCase();
        File privateKey = new File(pathAndFileName + "_" + algorithmName);
        File publicKey = new File(pathAndFileName + "_" + algorithmName + ".pub");
        if (privateKey.exists()) {
            assertTrue(privateKey.delete(), "Failed to delete existing private key file");
        }
        if (publicKey.exists()) {
            assertTrue(publicKey.delete(), "Failed to delete existing public key file");
        }
        MakeKeys.make(pathAndFileName, SignatureAlgorithm.RSA);

        assertTrue(privateKey.exists());
        assertTrue(publicKey.exists());
        assertTrue(privateKey.length() > 0);
        assertTrue(publicKey.length() > 0);

        assertTrue(privateKey.delete(), "Failed to delete private key file");
        assertTrue(publicKey.delete(), "Failed to delete public key file");
    }

    @Test
    void makeThrowsExceptionForExistingPrivateKeyFile() throws IOException {
        String path = Objects.requireNonNull(this.getClass().getResource("/")).getPath();
        String prefix = "id";
        String pathAndFileName = path + "/" + prefix;
        String algorithmName = SignatureAlgorithm.RSA.name().toLowerCase();
        File privateKey = new File(pathAndFileName + "_" + algorithmName);
        File publicKey = new File(pathAndFileName + "_" + algorithmName + ".pub");
        if (privateKey.exists()) {
            assertTrue(privateKey.delete(), "Failed to delete existing private key file");
        }
        if (publicKey.exists()) {
            assertTrue(publicKey.delete(), "Failed to delete existing public key file");
        }
        MakeKeys.make(pathAndFileName, SignatureAlgorithm.RSA);

        publicKey.delete();
        assertThrows(FileAlreadyExistsException.class, () -> MakeKeys.make(pathAndFileName, SignatureAlgorithm.RSA));

        privateKey.delete();
    }

    @Test
    void makeThrowsExceptionForExistingPublicKeyFile() throws IOException {
        String path = Objects.requireNonNull(this.getClass().getResource("/")).getPath();
        String prefix = "id";
        String pathAndFileName = path + "/" + prefix;
        String algorithmName = SignatureAlgorithm.RSA.name().toLowerCase();
        File privateKey = new File(pathAndFileName + "_" + algorithmName);
        File publicKey = new File(pathAndFileName + "_" + algorithmName + ".pub");
        if (privateKey.exists()) {
            assertTrue(privateKey.delete(), "Failed to delete existing private key file");
        }
        if (publicKey.exists()) {
            assertTrue(publicKey.delete(), "Failed to delete existing public key file");
        }
        MakeKeys.make(pathAndFileName, SignatureAlgorithm.RSA);

        privateKey.delete();
        assertThrows(FileAlreadyExistsException.class, () -> MakeKeys.make(pathAndFileName, SignatureAlgorithm.RSA));

        publicKey.delete();
    }

    @Test
    void makeWritesAProfileThatSigningCanUse(@TempDir File tempDir) throws Exception {
        File profileFile = new File(tempDir, "alice.yaml");
        String signer = "https://example.org/people/alice";
        MakeKeys.make(new File(tempDir, "keys/alice").getPath(), SignatureAlgorithm.RSA, signer, profileFile);

        NanopubProfile profile = new NanopubProfile(profileFile.getPath());
        assertEquals(signer, profile.getOrcidId());
        assertEquals(new File(tempDir, "keys/alice_rsa").getAbsolutePath(), profile.getPrivateKeyPath());
        assertTrue(new File(profile.getPrivateKeyPath()).isAbsolute());
        // The key files that the profile names can be loaded.
        assertNotNull(SignNanopub.loadKey(profile.getPrivateKeyPath(), SignatureAlgorithm.RSA).getPrivate());
        assertTrue(Files.readString(profileFile.toPath()).contains("public_key: " + profile.getPrivateKeyPath() + ".pub"));
    }

    @Test
    void makeDoesNotWriteOverAProfile(@TempDir File tempDir) throws IOException {
        File profileFile = new File(tempDir, "alice.yaml");
        Files.writeString(profileFile.toPath(), "orcid_id: https://example.org/people/someone-else\n");

        assertThrows(FileAlreadyExistsException.class, () -> MakeKeys.make(new File(tempDir, "alice").getPath(), SignatureAlgorithm.RSA, "https://example.org/people/alice", profileFile));
        // Nothing was created, and the profile is as it was.
        assertFalse(new File(tempDir, "alice_rsa").exists());
        assertEquals("https://example.org/people/someone-else", new NanopubProfile(profileFile.getPath()).getOrcidId());
    }

    @Test
    void makeNeedsAnIriForTheSigner(@TempDir File tempDir) {
        File profileFile = new File(tempDir, "alice.yaml");
        assertThrows(IllegalArgumentException.class, () -> MakeKeys.make(new File(tempDir, "alice").getPath(), SignatureAlgorithm.RSA, "alice", profileFile));
        assertFalse(new File(tempDir, "alice_rsa").exists());
        assertFalse(profileFile.exists());
    }

}
