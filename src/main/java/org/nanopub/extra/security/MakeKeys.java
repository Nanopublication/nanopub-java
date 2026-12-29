package org.nanopub.extra.security;

import com.beust.jcommander.ParameterException;
import jakarta.xml.bind.DatatypeConverter;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.nanopub.CliRunner;
import org.nanopub.NanopubProfile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;

/**
 * Command line tool to create RSA key files for signing nanopublications.
 */
public class MakeKeys extends CliRunner {

    /**
     * Default path and file name prefix for key files.
     */
    public static final String DEFAULT_KEYFILE_PREFIX = "~/.nanopub/id";

    @com.beust.jcommander.Parameter(names = "-f", description = "Path and file name prefix of key files")
    private String pathAndFilenamePrefix = DEFAULT_KEYFILE_PREFIX;

    @com.beust.jcommander.Parameter(names = "-a", description = "Signature algorithm: RSA, which is also the default (DSA is no longer supported for signing)")
    private SignatureAlgorithm algorithm = SignatureAlgorithm.RSA;

    @com.beust.jcommander.Parameter(names = "-s", description = "The IRI of the signer, typically an ORCID IRI. A profile file is then written too, which names the signer and the key files")
    private String signer;

    @com.beust.jcommander.Parameter(names = "--profile", description = "With -s: the profile file to write, defaults to ~/.nanopub/profile.yaml. A file that exists is not written over")
    private File profileFile;

    /**
     * Main method to run the MakeKeys command line tool.
     *
     * @param args Command line arguments
     * @throws java.io.IOException If an I/O error occurs while creating key files
     */
    public static void main(String[] args) throws IOException {
        try {
            MakeKeys obj = CliRunner.initJc(new MakeKeys(), args);
            obj.run();
        } catch (ParameterException ex) {
            System.exit(1);
        } catch (Exception ex) {
            ex.printStackTrace();
            System.exit(1);
        }
    }

    private void run() throws IOException {
        if (signer == null) {
            if (profileFile != null) {
                System.err.println("--profile needs the signer that the profile is for: give it with -s");
                throw new ParameterException("--profile without -s");
            }
            make(pathAndFilenamePrefix, algorithm);
        } else {
            File profile = profileFile != null ? profileFile : new File(NanopubProfile.IMPLICIT_PROFILE_FILE_NAME);
            make(pathAndFilenamePrefix, algorithm, signer, profile);
            System.out.println("Created profile file at: " + profile);
        }
        System.out.println("Created " + algorithm + " key files at: " + pathAndFilenamePrefix);
    }

    /**
     * Creates key files, and a profile file that names them and their signer, so that a tool
     * that is given the profile needs neither the key files nor the signer named. Nothing is
     * created if the profile file exists already.
     *
     * @param pathAndFilenamePrefix The path and filename prefix for the key files
     * @param algorithm             The signature algorithm to use: RSA
     * @param signer                The IRI of the signer, typically an ORCID IRI
     * @param profileFile           The profile file to write
     * @throws java.io.IOException      If a file exists already, or cannot be written
     * @throws IllegalArgumentException If the signer is not an IRI
     */
    public static void make(String pathAndFilenamePrefix, SignatureAlgorithm algorithm, String signer, File profileFile) throws IOException {
        try {
            SimpleValueFactory.getInstance().createIRI(signer);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("The signer is not an IRI: " + signer);
        }
        if (profileFile.exists()) throw new FileAlreadyExistsException("Profile file already exists: " + profileFile);
        make(pathAndFilenamePrefix, algorithm);
        // The paths are absolute, so that the profile can be used from any folder.
        String privateKeyPath = new File(SignatureUtils.getFullFilePath(pathAndFilenamePrefix) + "_" + algorithm.name().toLowerCase()).getAbsolutePath();
        NanopubProfile.write(profileFile, signer, privateKeyPath, privateKeyPath + ".pub");
    }

    /**
     * Creates RSA key files at the specified path and filename prefix.
     *
     * @param pathAndFilenamePrefix The path and filename prefix for the key files
     * @param algorithm             The signature algorithm to use: RSA
     * @throws java.io.IOException      If an I/O error occurs while creating key files
     * @throws IllegalArgumentException If the algorithm is one that is no longer supported
     */
    public static void make(String pathAndFilenamePrefix, SignatureAlgorithm algorithm) throws IOException {
        if (!algorithm.isSupportedForSigning()) {
            throw new IllegalArgumentException("Signing with " + algorithm.name() + " is no longer supported; use RSA");
        }

        // Preparation:
        String pathAndFilename = SignatureUtils.getFullFilePath(pathAndFilenamePrefix) + "_" + algorithm.name().toLowerCase();
        File publicKeyFile = new File(pathAndFilename + ".pub");
        if (publicKeyFile.exists()) {
            throw new FileAlreadyExistsException("Key file already exists: " + publicKeyFile);
        }
        File privateKeyFile = new File(pathAndFilename);
        if (privateKeyFile.exists()) {
            throw new FileAlreadyExistsException("Key file already exists: " + privateKeyFile);
        }
        File parentDir = privateKeyFile.getParentFile();
        if (parentDir != null) parentDir.mkdir();
        publicKeyFile.createNewFile();
        publicKeyFile.setReadable(true, false);
        publicKeyFile.setWritable(false, false);
        publicKeyFile.setWritable(true, true);
        privateKeyFile.createNewFile();
        privateKeyFile.setReadable(false, false);
        privateKeyFile.setReadable(true, true);
        privateKeyFile.setWritable(false, false);
        privateKeyFile.setWritable(true, true);

        // Creating and writing keys
        KeyPairGenerator keyPairGenerator;
        SecureRandom random;
        try {
            keyPairGenerator = KeyPairGenerator.getInstance(algorithm.name());
            random = SecureRandom.getInstance("SHA1PRNG");
        } catch (GeneralSecurityException ex) {
            throw new RuntimeException(ex);
        }
        keyPairGenerator.initialize(2048, random);
        KeyPair keyPair = keyPairGenerator.genKeyPair();

        try (FileOutputStream outPublic = new FileOutputStream(publicKeyFile)) {
            outPublic.write(DatatypeConverter.printBase64Binary(keyPair.getPublic().getEncoded()).getBytes());
        }
        try (FileOutputStream outPrivate = new FileOutputStream(privateKeyFile)) {
            outPrivate.write(DatatypeConverter.printBase64Binary(keyPair.getPrivate().getEncoded()).getBytes());
        }
    }

}
